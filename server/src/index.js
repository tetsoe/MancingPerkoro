// Mancing Perkoro server v0.2.5: one Worker, one account room (PondRoom) and
// one room Durable Object per map/pond area (MapRoom).
import { DurableObject } from "cloudflare:workers";
import {
  AREAS,
  CATALOG,
  FARM_PLOTS,
  FISH,
  MAP_IDS,
  MAX_ANIMALS,
  TITLES,
  addCatch,
  applyPlayerAction,
  applyXp,
  areaFor,
  basketCapacity,
  catalogEntry,
  defaultPlayer,
  isOwnerName,
  rollFish,
  sellBasket,
  titleFor,
  validateFish,
  validateUsername
} from "./game.js";

const AUTH_ID = "kolam-1"; // Existing account storage from earlier versions.
const REGION = "apac";
const TOKEN_TTL_MS = 30 * 24 * 60 * 60 * 1000;
const CATCH_COOLDOWN_MS = 1200;
const CHAT_COOLDOWN_MS = 1200;
const CHAT_MAX_LEN = 200;
const MUTE_DEFAULT_MINUTES = 5;
const MUTE_MAX_MINUTES = 1440;
const KICK_CLOSE_CODE = 4001;
const CLEANUP_FLAG = "maintenance:test-accounts-v1";
const TEST_ACCOUNTS = ["uji111", "teslogin1"];
const CHAT_HISTORY_MAX = 60;
const ONLINE_WINDOW_MS = 60000;

function json(data, status = 200, headers = {}) {
  return new Response(JSON.stringify(data), {
    status,
    headers: { "content-type": "application/json; charset=utf-8", "cache-control": "no-store", ...headers }
  });
}

function corsHeaders(env, request) {
  const origin = request ? (request.headers.get("Origin") || "") : "";
  let allow = env.ALLOWED_ORIGIN || "https://tetsoe.github.io";
  if (!env.ALLOWED_ORIGIN && (origin === "http://localhost" || origin.startsWith("http://localhost:") || origin === "http://127.0.0.1" || origin.startsWith("http://127.0.0.1:"))) {
    allow = origin;
  }
  return {
    "access-control-allow-origin": allow,
    "access-control-allow-headers": "content-type",
    "access-control-allow-methods": "GET,POST,OPTIONS"
  };
}

function randomHex(bytes = 16) {
  const buf = new Uint8Array(bytes);
  crypto.getRandomValues(buf);
  return [...buf].map((b) => b.toString(16).padStart(2, "0")).join("");
}

async function hashPassword(password, salt) {
  const key = await crypto.subtle.importKey("raw", new TextEncoder().encode(password), "PBKDF2", false, ["deriveBits"]);
  const bits = await crypto.subtle.deriveBits(
    { name: "PBKDF2", salt: new TextEncoder().encode(salt), iterations: 100000, hash: "SHA-256" },
    key,
    256
  );
  return [...new Uint8Array(bits)].map((b) => b.toString(16).padStart(2, "0")).join("");
}

function timingSafeEqual(a, b) {
  if (typeof a !== "string" || typeof b !== "string" || a.length !== b.length) return false;
  let diff = 0;
  for (let i = 0; i < a.length; i++) diff |= a.charCodeAt(i) ^ b.charCodeAt(i);
  return diff === 0;
}

function publicPlayer(account) {
  return { username: account.username, ...account.player };
}

function validatePassword(password) {
  return typeof password === "string" && password.length >= 4 && password.length <= 64;
}

/** Fills fields that older saves do not have yet and keeps the owner flag current. */
function normalizePlayer(account) {
  const d = defaultPlayer();
  const p = account.player && typeof account.player === "object" ? account.player : {};
  for (const k of Object.keys(d)) {
    if (p[k] === undefined || p[k] === null) {
      p[k] = typeof d[k] === "object" && d[k] !== null ? JSON.parse(JSON.stringify(d[k])) : d[k];
    }
  }
  p.look = { ...d.look, ...(p.look && typeof p.look === "object" ? p.look : {}) };
  if (typeof p.gender !== "string") p.gender = "male";
  if (!p.character || typeof p.character !== "object") p.character = { ...d.character };
  p.character = { ...d.character, ...p.character };
  p.owned = { ...d.owned, ...(p.owned && typeof p.owned === "object" ? p.owned : {}) };
  for (const k of Object.keys(d.owned)) {
    if (!Array.isArray(p.owned[k])) p.owned[k] = [...d.owned[k]];
  }
  p.house = { ...d.house, ...(p.house && typeof p.house === "object" ? p.house : {}) };
  if (!Array.isArray(p.house.items)) p.house.items = [];
  if (!Array.isArray(p.house.placed)) p.house.placed = [];
  if (!p.farm || typeof p.farm !== "object" || !Array.isArray(p.farm.plots)) {
    p.farm = { plots: Array(FARM_PLOTS).fill(null) };
  }
  while (p.farm.plots.length < FARM_PLOTS) p.farm.plots.push(null);
  if (!Array.isArray(p.animals)) p.animals = [];
  if (!p.produce || typeof p.produce !== "object" || Array.isArray(p.produce)) p.produce = {};
  if (!Array.isArray(p.storageFish)) p.storageFish = [];
  if (!Array.isArray(p.basket)) p.basket = [];
  if (!p.items || typeof p.items !== "object") p.items = { ...d.items };
  for (const k of ["friends", "requests", "sent", "proposals", "notices"]) {
    if (!Array.isArray(p[k])) p[k] = [];
  }
  p.gm = isOwnerName(account.username);
  if (typeof p.mutedUntil !== "number") p.mutedUntil = 0;
  p.banned = p.banned === true;
  if (!MAP_IDS.includes(p.map)) p.map = "kota";
  p.x = clamp(p.x, 24, 1576);
  p.y = clamp(p.y, 24, 976);
  p.level = Math.max(1, clampInt(p.level, 1, 100));
  p.xp = Math.max(0, Number(p.xp) || 0);
  p.money = Math.max(0, Math.floor(Number(p.money) || 0));
  account.player = p;
  return p;
}

export default {
  async fetch(request, env) {
    const url = new URL(request.url);
    const ch = corsHeaders(env, request);
    if (request.method === "OPTIONS") {
      return new Response(null, { status: 204, headers: ch });
    }
    if (url.pathname === "/api/health") {
      return json({
        ok: true,
        game: "Mancing Perkoro",
        version: "0.2.5",
        region: REGION,
        fish: FISH.length,
        maps: MAP_IDS.length
      }, 200, ch);
    }
    if (url.pathname.startsWith("/api/")) {
      const stub = env.ROOM.get(env.ROOM.idFromName(AUTH_ID), { locationHint: REGION });
      const res = await stub.fetch(request);
      const headers = new Headers(res.headers);
      for (const [k, v] of Object.entries(ch)) headers.set(k, v);
      return new Response(res.body, { status: res.status, statusText: res.statusText, headers });
    }
    if (url.pathname === "/ws") {
      const map = url.searchParams.get("map") || "kolam-1";
      if (!MAP_IDS.includes(map)) return json({ error: "Peta tidak dikenal." }, 404, ch);
      const id = env.MAPROOM.idFromName(map);
      const room = env.MAPROOM.get(id, { locationHint: REGION });
      const res = await room.fetch(request);
      const headers = new Headers(res.headers);
      for (const [k, v] of Object.entries(ch)) headers.set(k, v);
      return new Response(res.body, { status: res.status, statusText: res.statusText, headers });
    }
    return json({ ok: true, service: "mancing-perkoro-server" }, 200, ch);
  }
};

async function callAuth(env, path, body) {
  const stub = env.ROOM.get(env.ROOM.idFromName(AUTH_ID), { locationHint: REGION });
  const init = body === undefined
    ? { method: "GET" }
    : { method: "POST", headers: { "content-type": "application/json" }, body: JSON.stringify(body) };
  return stub.fetch(new Request("https://auth.internal" + path, init));
}

// ------------------------------------------------------------------ Account room

export class PondRoom extends DurableObject {
  constructor(ctx, env) {
    super(ctx, env);
  }

  async fetch(request) {
    await this.ensureCleanup();
    const url = new URL(request.url);
    if (url.pathname === "/api/register" && request.method === "POST") return this.handleRegister(request);
    if (url.pathname === "/api/login" && request.method === "POST") return this.handleLogin(request);
    if (url.pathname === "/api/save_character" && request.method === "POST") return this.handleSaveCharacter(request);
    if (url.pathname === "/api/action" && request.method === "POST") return this.handleAction(request);
    if (url.pathname === "/internal/auth") return this.internalAuth(url);
    if (url.pathname === "/internal/account") return this.internalAccount(url);
    if (url.pathname === "/internal/fish" && request.method === "POST") return this.internalFish(request);
    if (url.pathname === "/internal/sell" && request.method === "POST") return this.internalSell(request);
    if (url.pathname === "/internal/say" && request.method === "POST") return this.internalSay(request);
    if (url.pathname === "/internal/pos" && request.method === "POST") return this.internalPos(request);
    if (url.pathname === "/internal/presence" && request.method === "POST") return this.internalPresence(request);
    if (url.pathname === "/internal/gm" && request.method === "POST") return this.internalGm(request);
    return json({ error: "Not found" }, 404);
  }

  /** One-time removal of the old test accounts, run on first request after deploy. */
  async ensureCleanup() {
    if (await this.ctx.storage.get(CLEANUP_FLAG)) return;
    for (const name of TEST_ACCOUNTS) {
      await this.ctx.storage.delete(`acct:${name}`);
      await this.ctx.storage.delete(`name:${name}`);
    }
    const tokens = await this.ctx.storage.list({ prefix: "tok:" });
    for (const [key, value] of tokens) {
      if (value && TEST_ACCOUNTS.includes(String(value.username || "").toLowerCase())) {
        await this.ctx.storage.delete(key);
      }
    }
    await this.ctx.storage.put(CLEANUP_FLAG, true);
  }

  // ---------------------------------------------------------- accounts

  async handleRegister(request) {
    let body;
    try {
      body = await request.json();
    } catch {
      return json({ error: "Format data salah." }, 400);
    }
    const username = String(body.username || "").trim();
    const password = String(body.password || "");
    if (typeof body.username !== "string" || username.length === 0) {
      return json({ error: "username minimal 3 karakter" }, 400);
    }
    if (username.length < 3) return json({ error: "username minimal 3 karakter" }, 400);
    if (username.length > 16) return json({ error: "username maksimal 16 karakter" }, 400);
    if (!validateUsername(username)) return json({ error: "username hanya boleh huruf, angka, dan garis bawah" }, 400);
    if (!validatePassword(password)) return json({ error: "password minimal 4 karakter" }, 400);
    const key = username.toLowerCase();
    if (await this.ctx.storage.get(`acct:${key}`)) return json({ error: "username sudah dipakai" }, 409);
    const salt = randomHex(16);
    const hash = await hashPassword(password, salt);
    const account = { username, salt, hash, createdAt: Date.now(), player: defaultPlayer() };
    normalizePlayer(account);
    await this.ctx.storage.put(`acct:${key}`, account);
    await this.ctx.storage.put(`name:${key}`, username);
    const token = await this.issueToken(account);
    return json({ token, player: publicPlayer(account) });
  }

  async handleLogin(request) {
    let body;
    try {
      body = await request.json();
    } catch {
      return json({ error: "Format data salah." }, 400);
    }
    const username = String(body.username || "").trim();
    const password = String(body.password || "");
    const account = await this.getAccount(username);
    if (!account) return json({ error: "username tidak ditemukan" }, 401);
    const hash = await hashPassword(password, account.salt);
    if (!timingSafeEqual(hash, account.hash)) return json({ error: "password salah" }, 401);
    normalizePlayer(account);
    await this.saveAccount(account);
    if (account.player.banned) return json({ error: "akun kamu diblokir" }, 403);
    const token = await this.issueToken(account);
    return json({ token, player: publicPlayer(account) });
  }

  async handleSaveCharacter(request) {
    let body;
    try { body = await request.json(); } catch { return json({ error: "Format data salah." }, 400); }
    const account = await this.accountForToken(String(body.token || ""));
    if (!account) return json({ error: "Sesi berakhir." }, 401);
    normalizePlayer(account);
    const c = body.character && typeof body.character === "object" ? body.character : {};
    const gender = c.gender === "female" ? "female" : "male";
    account.player.gender = gender;
    account.player.character = {
      gender,
      skin: Number.isFinite(c.skin) ? Math.max(0, Math.min(3, Math.trunc(c.skin))) : 0,
      hair: Number.isFinite(c.hair) ? Math.max(0, Math.min(3, Math.trunc(c.hair))) : 0,
      face: Number.isFinite(c.face) ? Math.max(0, Math.min(3, Math.trunc(c.face))) : 0,
      clothes: Number.isFinite(c.clothes) ? Math.max(0, Math.min(3, Math.trunc(c.clothes))) : 0,
      sprite: String(c.sprite || "chef")
    };
    await this.saveAccount(account);
    return json({ ok: true, player: publicPlayer(account) });
  }

  async getAccount(username) {
    const key = String(username || "").trim().toLowerCase();
    if (!key) return null;
    return (await this.ctx.storage.get(`acct:${key}`)) || null;
  }

  async saveAccount(account) {
    await this.ctx.storage.put(`acct:${account.username.toLowerCase()}`, account);
  }

  async issueToken(account) {
    const token = randomHex(24);
    await this.ctx.storage.put(`tok:${token}`, { username: account.username, expiresAt: Date.now() + TOKEN_TTL_MS });
    return token;
  }

  async accountForToken(token) {
    if (!token) return null;
    const entry = await this.ctx.storage.get(`tok:${token}`);
    if (!entry || entry.expiresAt < Date.now()) return null;
    return this.getAccount(entry.username);
  }

  async isOnline(username) {
    const at = await this.ctx.storage.get(`presence:${username.toLowerCase()}`);
    return typeof at === "number" && at > 0 && Date.now() - at < ONLINE_WINDOW_MS;
  }

  // ---------------------------------------------------------- /api/action

  async handleAction(request) {
    let body;
    try {
      body = await request.json();
    } catch {
      return json({ error: "Format data salah." }, 400);
    }
    const account = await this.accountForToken(String(body.token || ""));
    if (!account) return json({ error: "Sesi berakhir. Silakan login lagi." }, 401);
    normalizePlayer(account);
    if (account.player.banned) return json({ error: "akun kamu diblokir" }, 403);
    const player = account.player;
    const type = String(body.action || "");
    const now = Date.now();
    const reply = (extra = {}) => json({ ok: true, player: publicPlayer(account), ...extra });
    const fail = (error) => json({ error }, 400);

    if (type === "sync") {
      const presence = {};
      for (const f of player.friends) presence[f] = await this.isOnline(f);
      return reply({ presence });
    }
    if (type === "clearNotices") {
      player.notices = [];
      await this.saveAccount(account);
      return reply();
    }
    if (type === "travel") {
      const map = String(body.map || "");
      if (!MAP_IDS.includes(map)) return fail("Peta tidak dikenal.");
      const area = areaFor(map);
      if (area && player.level < area.minLevel) return fail(`Perlu level ${area.minLevel} untuk masuk ${area.name}.`);
      player.map = map;
      player.x = clamp(body.x, 24, 1576);
      player.y = clamp(body.y, 24, 976);
      await this.saveAccount(account);
      return reply();
    }
    if (type === "setTitle") {
      const r = applyPlayerAction(player, { action: type, title: body.title }, now);
      if (!r.ok) return fail(r.error);
      await this.saveAccount(account);
      return reply();
    }
    if (["buy", "equip", "farmPlant", "farmWater", "farmHarvest", "animalFeed", "animalCollect", "sellProduce", "storeBasket", "sellStorage", "housePlace", "houseRemove"].includes(type)) {
      const r = applyPlayerAction(player, body, now);
      if (!r.ok) return fail(r.error);
      await this.saveAccount(account);
      return reply(r.amount !== undefined ? { amount: r.amount } : {});
    }

    if (type === "friendSearch") {
      const q = String(body.q || "").trim().toLowerCase();
      if (q.length < 1) return reply({ results: [] });
      const all = await this.ctx.storage.list({ prefix: "acct:" });
      const results = [];
      for (const [, acc] of all) {
        if (!acc || !acc.username) continue;
        if (acc.username.toLowerCase() === account.username.toLowerCase()) continue;
        if (!acc.username.toLowerCase().includes(q)) continue;
        const p = normalizePlayer(acc);
        results.push({
          n: acc.username,
          level: p.level,
          title: p.title || "",
          gm: p.gm === true,
          relation: player.friends.includes(acc.username) ? "friend" : player.requests.includes(acc.username) ? "request" : "none"
        });
        if (results.length >= 12) break;
      }
      results.sort((a, b) => a.n.localeCompare(b.n));
      return reply({ results });
    }
    if (type === "friendRequest") {
      const target = await this.getAccount(String(body.name || ""));
      if (!target) return fail("Pemain tidak ditemukan.");
      const tp = normalizePlayer(target);
      if (target.username.toLowerCase() === account.username.toLowerCase()) return fail("Tidak bisa menambahkan diri sendiri.");
      if (player.friends.includes(target.username)) return fail("Sudah berteman.");
      if (tp.requests.includes(account.username)) return fail("Permintaan sudah dikirim.");
      if (tp.friends.includes(account.username)) {
        player.friends.push(target.username);
        await this.saveAccount(account);
        return reply({ msg: "Kalian sekarang berteman." });
      }
      tp.requests.push(account.username);
      if (!player.sent.includes(target.username)) player.sent.push(target.username);
      await this.saveAccount(target);
      await this.saveAccount(account);
      return reply({ msg: `Permintaan teman dikirim ke ${target.username}.` });
    }
    if (type === "friendAccept" || type === "friendReject") {
      const name = String(body.name || "");
      if (!player.requests.includes(name)) return fail("Permintaan tidak ditemukan.");
      const target = await this.getAccount(name);
      player.requests = player.requests.filter((n) => n !== name);
      if (target) {
        const tp = normalizePlayer(target);
        tp.sent = tp.sent.filter((n) => n !== account.username);
        if (type === "friendAccept") {
          if (!player.friends.includes(target.username)) player.friends.push(target.username);
          if (!tp.friends.includes(account.username)) tp.friends.push(account.username);
          tp.notices.push(`${account.username} menerima permintaan temanmu.`);
        } else {
          tp.notices.push(`${account.username} menolak permintaan temanmu.`);
        }
        await this.saveAccount(target);
      }
      await this.saveAccount(account);
      return reply({ msg: type === "friendAccept" ? "Permintaan teman diterima." : "Permintaan teman ditolak." });
    }
    if (type === "friendRemove") {
      const name = String(body.name || "");
      player.friends = player.friends.filter((n) => n !== name);
      const target = await this.getAccount(name);
      if (target) {
        const tp = normalizePlayer(target);
        tp.friends = tp.friends.filter((n) => n !== account.username);
        await this.saveAccount(target);
      }
      await this.saveAccount(account);
      return reply({ msg: `${name} dihapus dari teman.` });
    }
    if (type === "friends") {
      const list = [];
      for (const name of player.friends) {
        const acc = await this.getAccount(name);
        const p = acc ? normalizePlayer(acc) : null;
        list.push({
          n: name,
          online: await this.isOnline(name),
          level: p ? p.level : 0,
          title: p ? p.title || "" : "",
          gm: p ? p.gm === true : false,
          map: p ? p.map : "kota"
        });
      }
      return reply({ friends: list, requests: player.requests, proposals: player.proposals });
    }
    if (type === "profile") {
      const acc = await this.getAccount(String(body.name || account.username));
      if (!acc) return fail("Pemain tidak ditemukan.");
      const p = normalizePlayer(acc);
      return reply({
        profile: {
          n: acc.username,
          level: p.level,
          xp: p.xp,
          title: p.title || "",
          gm: p.gm === true,
          partner: p.partner || null,
          map: p.map,
          look: p.look,
          basket: p.basket.length,
          online: await this.isOnline(acc.username),
          married: p.partner ? true : false
        }
      });
    }
    if (type === "dmSend") {
      const toName = String(body.to || "");
      const text = String(body.msg || "").replace(/\s+/g, " ").trim().slice(0, CHAT_MAX_LEN);
      if (!text) return fail("Pesan kosong.");
      if (!player.friends.includes(toName)) return fail("DM hanya untuk teman.");
      if (player.mutedUntil > now) {
        const mins = Math.ceil((player.mutedUntil - now) / 60000);
        return fail(`Kamu sedang dibisukan oleh GM (${mins} menit lagi).`);
      }
      const target = await this.getAccount(toName);
      if (!target) return fail("Pemain tidak ditemukan.");
      const key = dmKey(account.username, target.username);
      const list = (await this.ctx.storage.get(key)) || [];
      list.push({ from: account.username, to: target.username, msg: text, at: now, read: false });
      while (list.length > 100) list.shift();
      await this.ctx.storage.put(key, list);
      return reply({ msg: "Terkirim." });
    }
    if (type === "dmList") {
      const conversations = [];
      for (const name of player.friends) {
        const list = (await this.ctx.storage.get(dmKey(account.username, name))) || [];
        const last = list.length ? list[list.length - 1] : null;
        let unread = 0;
        for (const m of list) if (m.to === account.username && !m.read) unread++;
        conversations.push({
          n: name,
          last: last ? last.msg : "",
          at: last ? last.at : 0,
          from: last ? last.from : "",
          unread,
          online: await this.isOnline(name)
        });
      }
      conversations.sort((a, b) => b.at - a.at);
      return reply({ conversations });
    }
    if (type === "dmHistory") {
      const withName = String(body.with || "");
      if (!player.friends.includes(withName)) return fail("DM hanya untuk teman.");
      const key = dmKey(account.username, withName);
      const list = (await this.ctx.storage.get(key)) || [];
      let changed = false;
      for (const m of list) {
        if (m.to === account.username && !m.read) {
          m.read = true;
          changed = true;
        }
      }
      if (changed) await this.ctx.storage.put(key, list);
      return reply({ messages: list.slice(-40).map((m) => ({ from: m.from, text: m.msg, at: m.at })) });
    }
    if (type === "propose") {
      const target = await this.getAccount(String(body.to || ""));
      if (!target) return fail("Pemain tidak ditemukan.");
      const tp = normalizePlayer(target);
      if (target.username.toLowerCase() === account.username.toLowerCase()) return fail("Tidak bisa melamar diri sendiri.");
      if (player.partner) return fail("Kamu sudah punya pasangan.");
      if (tp.partner) return fail(`${target.username} sudah punya pasangan.`);
      if (tp.proposals.includes(account.username)) return fail("Lamaran sudah dikirim.");
      if (!player.friends.includes(target.username)) return fail("Berteman dulu sebelum melamar.");
      tp.proposals.push(account.username);
      await this.saveAccount(target);
      return reply({ msg: `Lamaran dikirim ke ${target.username}.` });
    }
    if (type === "respondProposal") {
      const fromName = String(body.from || "");
      const accept = body.accept === true;
      if (!player.proposals.includes(fromName)) return fail("Lamaran tidak ditemukan.");
      player.proposals = player.proposals.filter((n) => n !== fromName);
      const other = await this.getAccount(fromName);
      if (other) {
        const op = normalizePlayer(other);
        if (accept) {
          if (op.partner || player.partner) {
            await this.saveAccount(account);
            return fail("Salah satu sudah punya pasangan.");
          }
          player.partner = other.username;
          op.partner = account.username;
          op.notices.push(`${account.username} menerima lamaranmu.`);
        } else {
          op.notices.push(`${account.username} menolak lamaranmu.`);
        }
        await this.saveAccount(other);
      } else if (accept) {
        return fail("Pemain tidak ditemukan.");
      }
      await this.saveAccount(account);
      return reply({ msg: accept ? `Sekarang kamu berpacaran dengan ${fromName}.` : "Lamaran ditolak." });
    }
    if (type === "breakup") {
      if (!player.partner) return fail("Kamu belum punya pasangan.");
      const otherName = player.partner;
      player.partner = null;
      const other = await this.getAccount(otherName);
      if (other) {
        const op = normalizePlayer(other);
        op.partner = null;
        op.notices.push(`${account.username} memutuskan hubungan.`);
        await this.saveAccount(other);
      }
      await this.saveAccount(account);
      return reply({ msg: `Kamu putus dengan ${otherName}.` });
    }
    if (type === "visit") {
      const acc = await this.getAccount(String(body.name || ""));
      if (!acc) return fail("Pemain tidak ditemukan.");
      const p = normalizePlayer(acc);
      return reply({ target: { n: acc.username, map: p.map, x: p.x, y: p.y } });
    }
    if (type === "chatHistory") {
      const map = String(body.map || player.map);
      if (!MAP_IDS.includes(map)) return fail("Peta tidak dikenal.");
      const messages = (await this.ctx.storage.get(`chat:${map}`)) || [];
      return reply({ messages });
    }
    return fail("Aksi tidak dikenal.");
  }

  // ---------------------------------------------------------- internal API

  async internalAuth(url) {
    const account = await this.accountForToken(url.searchParams.get("token") || "");
    if (!account) return json({ error: "unauthorized" }, 401);
    normalizePlayer(account);
    if (account.player.banned) return json({ error: "akun kamu diblokir", banned: true }, 403);
    return json({ username: account.username, player: publicPlayer(account) });
  }

  async internalAccount(url) {
    const acc = await this.getAccount(url.searchParams.get("name") || "");
    if (!acc) return json({ error: "not found" }, 404);
    normalizePlayer(acc);
    return json({ username: acc.username, player: publicPlayer(acc) });
  }

  async internalFish(request) {
    const body = await request.json().catch(() => ({}));
    const account = await this.getAccount(body.username);
    if (!account) return json({ error: "Pemain tidak ditemukan." }, 404);
    const p = normalizePlayer(account);
    const now = Date.now();
    if (p.banned) return json({ error: "akun kamu diblokir", banned: true }, 403);
    if (p.basket.length >= basketCapacity(p.level)) return json({ error: "Keranjang penuh, bro. Jual dulu ah." }, 400);
    const map = String(body.map || p.map);
    const fish = rollFish(p.level, Math.random, areaFor(map) ? map : null);
    addCatch(p, fish);
    const before = p.level;
    applyXp(p, fish.xp);
    if (!p.title) p.title = titleFor(p.level);
    await this.saveAccount(account);
    return json({ ok: true, fish, levelUp: p.level > before, level: p.level, player: publicPlayer(account) });
  }

  async internalSell(request) {
    const body = await request.json().catch(() => ({}));
    const account = await this.getAccount(body.username);
    if (!account) return json({ error: "Pemain tidak ditemukan." }, 404);
    const p = normalizePlayer(account);
    const amount = sellBasket(p);
    await this.saveAccount(account);
    return json({ ok: true, amount, player: publicPlayer(account) });
  }

  async internalSay(request) {
    const body = await request.json().catch(() => ({}));
    const account = await this.getAccount(body.username);
    if (!account) return json({ error: "Pemain tidak ditemukan." }, 404);
    const p = normalizePlayer(account);
    const now = Date.now();
    if (p.banned) return json({ error: "akun kamu diblokir", banned: true }, 403);
    if (p.mutedUntil > now) {
      const mins = Math.ceil((p.mutedUntil - now) / 60000);
      return json({ error: `Kamu sedang dibisukan oleh GM (${mins} menit lagi).` }, 403);
    }
    const text = String(body.msg || "").replace(/\s+/g, " ").trim().slice(0, CHAT_MAX_LEN);
    if (!text) return json({ error: "" }, 400);
    const map = String(body.map || p.map);
    const entry = { from: account.username, gm: p.gm === true, title: p.title || "", msg: text, at: now };
    const list = (await this.ctx.storage.get(`chat:${map}`)) || [];
    list.push(entry);
    while (list.length > CHAT_HISTORY_MAX) list.shift();
    await this.ctx.storage.put(`chat:${map}`, list);
    return json({ ok: true, chat: entry });
  }

  async internalPos(request) {
    const body = await request.json().catch(() => ({}));
    const account = await this.getAccount(body.username);
    if (!account) return json({ error: "not found" }, 404);
    const p = normalizePlayer(account);
    const map = String(body.map || "");
    if (MAP_IDS.includes(map) && p.map === map) {
      p.x = clamp(body.x, 24, 1576);
      p.y = clamp(body.y, 24, 976);
      await this.saveAccount(account);
    }
    return json({ ok: true });
  }

  async internalPresence(request) {
    const body = await request.json().catch(() => ({}));
    const name = String(body.username || "").toLowerCase();
    if (!name) return json({ error: "not found" }, 404);
    await this.ctx.storage.put(`presence:${name}`, body.online ? Date.now() : 0);
    return json({ ok: true });
  }

  async internalGm(request) {
    const body = await request.json().catch(() => ({}));
    const op = String(body.op || "list");
    const targetName = String(body.target || "").trim();
    const targetKey = targetName.toLowerCase();
    const now = Date.now();
    let message = "";
    if (op !== "list") {
      const target = await this.getAccount(targetKey);
      if (!target) return json({ error: "Pemain tidak ditemukan.", entries: await this.gmEntries() }, 404);
      const tp = normalizePlayer(target);
      if (op === "kick") {
        message = `${target.username} dikeluarkan dari kolam.`;
      } else if (op === "mute") {
        let minutes = Number(body.minutes);
        if (!Number.isFinite(minutes)) minutes = MUTE_DEFAULT_MINUTES;
        minutes = Math.min(MUTE_MAX_MINUTES, Math.max(1, Math.round(minutes)));
        tp.mutedUntil = now + minutes * 60000;
        message = `${target.username} dibisukan ${minutes} menit.`;
      } else if (op === "unmute") {
        tp.mutedUntil = 0;
        message = `Bisu ${target.username} dilepas.`;
      } else if (op === "ban") {
        tp.banned = true;
        message = `${target.username} diblokir.`;
      } else if (op === "unban") {
        tp.banned = false;
        message = `Blokir ${target.username} dilepas.`;
      } else {
        return json({ error: "Aksi tidak dikenal." }, 400);
      }
      await this.saveAccount(target);
    }
    return json({ ok: true, message, entries: await this.gmEntries() });
  }

  async gmEntries() {
    const now = Date.now();
    const accounts = await this.ctx.storage.list({ prefix: "acct:" });
    const entries = [];
    for (const [, account] of accounts) {
      if (!account || !account.username) continue;
      const player = normalizePlayer(account);
      const mutedUntil = Number(player.mutedUntil) || 0;
      const mutedMinutes = mutedUntil > now ? Math.ceil((mutedUntil - now) / 60000) : 0;
      const online = await this.isOnline(account.username);
      const banned = player.banned === true;
      if (!online && !banned && mutedMinutes <= 0) continue;
      entries.push({ n: account.username, online, muted: mutedMinutes, banned });
      if (entries.length >= 80) break;
    }
    entries.sort((a, b) => Number(b.online) - Number(a.online) || a.n.localeCompare(b.n));
    return entries;
  }
}

function dmKey(a, b) {
  return "dm:" + [a.toLowerCase(), b.toLowerCase()].sort().join("|");
}

// ------------------------------------------------------------------ Map room

export class MapRoom extends DurableObject {
  constructor(ctx, env) {
    super(ctx, env);
    /** @type {Map<WebSocket, {username: string, gm: boolean, title: string, look: object, x: number, y: number, d: number, a: number, lastCatchAt: number, lastMoveAt: number, lastPosSave: number, map: string}>} */
    this.sessions = new Map();
    this.dirty = false;
    this.lastBroadcast = 0;
    this.lastPing = 0;
    this.mapId = "";
    this.timer = setInterval(() => this.tick(), 120);
  }

  async fetch(request) {
    const url = new URL(request.url);
    const map = url.searchParams.get("map") || "kolam-1";
    if (!MAP_IDS.includes(map)) return json({ error: "Peta tidak dikenal." }, 404);
    this.mapId = map;
    if (url.pathname === "/ws") return this.handleWebSocket(request, url, map);
    return json({ error: "Not found" }, 404);
  }

  async handleWebSocket(request, url, map) {
    if (request.headers.get("upgrade") !== "websocket") return json({ error: "Expected websocket upgrade." }, 426);
    const token = url.searchParams.get("token") || "";
    const res = await callAuth(this.env, `/internal/auth?token=${encodeURIComponent(token)}`);
    if (res.status === 401) return new Response("Unauthorized", { status: 401 });
    if (res.status === 403) {
      const body = await res.json().catch(() => ({}));
      return json({ error: body.error || "akun kamu diblokir" }, 403);
    }
    const data = await res.json();
    const player = data.player;
    const area = areaFor(map);
    if (area && player.level < area.minLevel) {
      return json({ error: `Perlu level ${area.minLevel} untuk masuk ${area.name}.` }, 403);
    }
    const pair = new WebSocketPair();
    const [client, server] = Object.values(pair);
    server.accept();
    const session = {
      username: data.username,
      gm: player.gm === true,
      title: player.title || "",
      look: player.look || {},
      x: player.map === map ? clamp(player.x, 24, 1576) : 800,
      y: player.map === map ? clamp(player.y, 24, 976) : 600,
      d: 1,
      a: 0,
      lastCatchAt: 0,
      lastMoveAt: 0,
      lastChatAt: 0,
      lastPosSave: 0,
      map
    };
    this.sessions.set(server, session);
    await callAuth(this.env, "/internal/presence", { username: session.username, online: true });
    const others = [];
    for (const [ws, s] of this.sessions) {
      if (ws === server) continue;
      others.push(this.wire(s));
    }
    server.send(JSON.stringify({ t: "welcome", you: player, players: others, online: this.sessions.size, map }));
    this.dirty = true;

    server.addEventListener("message", (event) => {
      this.onMessage(server, event.data, map).catch(() => {
        try { server.send(JSON.stringify({ t: "sys", msg: "Ada gangguan kecil di server. Coba lagi ya." })); } catch {}
      });
    });
    const drop = () => {
      if (this.sessions.delete(server)) {
        this.dirty = true;
        this.refreshPresence(session.username);
      }
    };
    server.addEventListener("close", drop);
    server.addEventListener("error", drop);
    return new Response(null, { status: 101, webSocket: client });
  }

  wire(s) {
    return { n: s.username, x: s.x, y: s.y, d: s.d, a: s.a, g: s.gm, title: s.title || "", lk: s.look || {} };
  }

  async refreshPresence(username) {
    let stillHere = false;
    for (const s of this.sessions.values()) {
      if (s.username.toLowerCase() === username.toLowerCase()) stillHere = true;
    }
    await callAuth(this.env, "/internal/presence", { username, online: stillHere });
  }

  async onMessage(ws, raw, map) {
    const session = this.sessions.get(ws);
    if (!session) return;
    let msg;
    try {
      msg = JSON.parse(raw);
    } catch {
      return;
    }
    if (!msg || typeof msg !== "object") return;
    switch (msg.t) {
      case "move": {
        const now = Date.now();
        if (now - session.lastMoveAt < 40) return;
        session.lastMoveAt = now;
        session.x = clamp(msg.x, 24, 1576);
        session.y = clamp(msg.y, 24, 976);
        session.d = msg.d === -1 ? -1 : 1;
        session.a = clampInt(msg.a, 0, 3);
        this.dirty = true;
        if (now - session.lastPosSave > 1500) {
          session.lastPosSave = now;
          await callAuth(this.env, "/internal/pos", { username: session.username, map, x: session.x, y: session.y });
        }
        break;
      }
      case "cast":
        session.a = 1;
        this.dirty = true;
        break;
      case "catch":
        await this.onCatch(ws, session, map);
        break;
      case "sell":
        await this.onSell(ws, session, map);
        break;
      case "sync": {
        const res = await callAuth(this.env, `/internal/auth?token=${encodeURIComponent("")}`);
        // Token is not stored in the session; ask the client to reconnect after a re-login.
        if (res.ok) {
          const data = await res.json().catch(() => ({}));
          if (data.player) ws.send(JSON.stringify({ t: "welcome", you: data.player, players: [], online: this.sessions.size, map }));
        }
        break;
      }
      case "say":
        await this.onSay(ws, session, msg, map);
        break;
      case "gm":
        await this.onGm(ws, session, msg);
        break;
      default:
        break;
    }
  }

  async onCatch(ws, session, map) {
    const now = Date.now();
    if (now - session.lastCatchAt < CATCH_COOLDOWN_MS) {
      ws.send(JSON.stringify({ t: "catch_failed", msg: "Sabar dikit, pancingnya masih capek." }));
      return;
    }
    session.lastCatchAt = now;
    const res = await callAuth(this.env, "/internal/fish", { username: session.username, map });
    const data = await res.json().catch(() => ({}));
    if (!res.ok || !data.fish) {
      ws.send(JSON.stringify({ t: "catch_failed", msg: data.error || "Gagal menarik ikan." }));
      if (res.status === 403) try { ws.close(KICK_CLOSE_CODE, "banned"); } catch {}
      return;
    }
    ws.send(JSON.stringify({ t: "caught", fish: data.fish, player: data.player }));
    if (data.levelUp) this.broadcast({ t: "sys", msg: `${session.username} naik ke Lv ${data.level}!` });
  }

  async onSell(ws, session, map) {
    const res = await callAuth(this.env, "/internal/sell", { username: session.username });
    const data = await res.json().catch(() => ({}));
    if (res.ok) ws.send(JSON.stringify({ t: "sold", amount: data.amount || 0, player: data.player }));
    await callAuth(this.env, "/internal/pos", { username: session.username, map, x: session.x, y: session.y });
  }

  async onSay(ws, session, msg, map) {
    const now = Date.now();
    if (now - session.lastChatAt < CHAT_COOLDOWN_MS) return;
    const res = await callAuth(this.env, "/internal/say", { username: session.username, msg: msg.msg, map });
    const data = await res.json().catch(() => ({}));
    if (!res.ok) {
      if (data.error) ws.send(JSON.stringify({ t: "sys", msg: data.error }));
      if (res.status === 403 && data.banned) try { ws.close(KICK_CLOSE_CODE, "banned"); } catch {}
      return;
    }
    session.lastChatAt = now;
    session.title = data.chat.title || session.title;
    this.broadcast({ t: "chat", from: data.chat.from, gm: data.chat.gm, title: data.chat.title, msg: data.chat.msg });
  }

  async onGm(ws, session, msg) {
    if (session.gm !== true) {
      ws.send(JSON.stringify({ t: "gm_denied" }));
      return;
    }
    const op = String(msg.action || "list");
    const targetName = String(msg.target || "").trim();
    if (op !== "list" && targetName.toLowerCase() === session.username.toLowerCase() && op !== "mute" && op !== "unmute") {
      ws.send(JSON.stringify({ t: "sys", msg: "Tidak bisa dipakai ke akun sendiri." }));
      await this.sendGmList(ws);
      return;
    }
    const res = await callAuth(this.env, "/internal/gm", { op, target: targetName, minutes: msg.minutes });
    const data = await res.json().catch(() => ({}));
    if (data.message) ws.send(JSON.stringify({ t: "sys", msg: data.message }));
    if (!res.ok && data.error) ws.send(JSON.stringify({ t: "sys", msg: data.error }));
    if (op === "kick" || op === "ban") {
      for (const [sock, s] of [...this.sessions]) {
        if (s.username.toLowerCase() !== targetName.toLowerCase()) continue;
        try {
          sock.send(JSON.stringify({
            t: "sys",
            msg: op === "ban" ? "akun kamu diblokir" : "Kamu dikeluarkan dari kolam oleh GM."
          }));
        } catch {}
        try { sock.close(KICK_CLOSE_CODE, op === "ban" ? "banned" : "kicked"); } catch {}
        this.sessions.delete(sock);
        this.dirty = true;
      }
    }
    ws.send(JSON.stringify({ t: "gm_list", players: data.entries || [] }));
  }

  async sendGmList(ws) {
    const res = await callAuth(this.env, "/internal/gm", { op: "list" });
    const data = await res.json().catch(() => ({}));
    ws.send(JSON.stringify({ t: "gm_list", players: data.entries || [] }));
  }

  broadcast(payload) {
    const text = JSON.stringify(payload);
    for (const ws of this.sessions.keys()) {
      try { ws.send(text); } catch {}
    }
  }

  tick() {
    const now = Date.now();
    if (now - this.lastPing > 15000 && this.sessions.size > 0) {
      this.lastPing = now;
      const names = new Set();
      for (const s of this.sessions.values()) names.add(s.username);
      for (const n of names) {
        callAuth(this.env, "/internal/presence", { username: n, online: true }).catch(() => {});
      }
    }
    if (!this.dirty) return;
    this.dirty = false;
    if (this.sessions.size === 0) return;
    if (now - this.lastBroadcast < 100) return;
    this.dirty = false;
    if (this.sessions.size === 0) return;
    if (now - this.lastBroadcast < 100) return;
    this.lastBroadcast = now;
    const players = [];
    for (const s of this.sessions.values()) players.push(this.wire(s));
    this.broadcast({ t: "players", players, online: this.sessions.size });
  }
}

function clamp(value, min, max) {
  const n = Number(value);
  if (!Number.isFinite(n)) return min;
  return Math.min(max, Math.max(min, Math.round(n)));
}

function clampInt(value, min, max) {
  const n = Number(value);
  if (!Number.isFinite(n)) return min;
  return Math.min(max, Math.max(min, Math.trunc(n)));
}

// Exported for tests only; not used by the Worker itself.
export const __test__ = { validateFish, catalogEntry, MAX_ANIMALS };