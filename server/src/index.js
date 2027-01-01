// Mancing Perkoro server: one Worker, one Durable Object per pond.
// All player data lives in the Durable Object storage, so the game is online-first.
import { DurableObject } from "cloudflare:workers";
import {
  FISH,
  addCatch,
  applyXp,
  basketCapacity,
  defaultPlayer,
  isOwnerName,
  rollFish,
  sellBasket,
  titleFor,
  validateFish,
  validateUsername
} from "./game.js";

const ROOM_ID = "kolam-1";
const ROOM_LOCATION = "apac"; // Singapore region, close to Indonesia.
const TOKEN_TTL_MS = 30 * 24 * 60 * 60 * 1000;
const CATCH_COOLDOWN_MS = 1200;
const CHAT_COOLDOWN_MS = 1200;
const CHAT_MAX_LEN = 200;
const MUTE_DEFAULT_MINUTES = 5;
const MUTE_MAX_MINUTES = 1440;
const KICK_CLOSE_CODE = 4001;
const CLEANUP_FLAG = "maintenance:test-accounts-v1";
const TEST_ACCOUNTS = ["uji111", "teslogin1"];

function json(data, status = 200, headers = {}) {
  return new Response(JSON.stringify(data), {
    status,
    headers: { "content-type": "application/json; charset=utf-8", "cache-control": "no-store", ...headers }
  });
}

function corsHeaders(env) {
  return {
    "access-control-allow-origin": env.ALLOWED_ORIGIN || "*",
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

/** Fills fields that older saves may not have yet and keeps the owner flag current. */
function normalizePlayer(account) {
  const player = account.player;
  if (!player || typeof player !== "object") {
    account.player = defaultPlayer();
  }
  const p = account.player;
  p.gm = isOwnerName(account.username);
  if (typeof p.mutedUntil !== "number") p.mutedUntil = 0;
  p.banned = p.banned === true;
  return p;
}

export default {
  async fetch(request, env) {
    const url = new URL(request.url);
    if (request.method === "OPTIONS") {
      return new Response(null, { status: 204, headers: corsHeaders(env) });
    }
    if (url.pathname === "/api/health") {
      return json({ ok: true, game: "Mancing Perkoro", region: ROOM_LOCATION, fish: FISH.length }, 200, corsHeaders(env));
    }
    if (url.pathname.startsWith("/api/") || url.pathname === "/ws") {
      const id = env.ROOM.idFromName(ROOM_ID);
      const room = env.ROOM.get(id, { locationHint: ROOM_LOCATION });
      return room.fetch(request);
    }
    return json({ ok: true, service: "mancing-perkoro-server" }, 200, corsHeaders(env));
  }
};

export class PondRoom extends DurableObject {
  constructor(ctx, env) {
    super(ctx, env);
    /** @type {Map<WebSocket, {username: string, x: number, y: number, d: number, a: number}>} */
    this.sessions = new Map();
    this.dirty = false;
    this.lastBroadcast = 0;
    this.timer = setInterval(() => this.tick(), 120);
  }

  async fetch(request) {
    await this.ensureCleanup();
    const url = new URL(request.url);
    if (url.pathname === "/ws") {
      return this.handleWebSocket(request, url);
    }
    if (request.method === "POST" && url.pathname === "/api/register") {
      return this.handleRegister(request);
    }
    if (request.method === "POST" && url.pathname === "/api/login") {
      return this.handleLogin(request);
    }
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

  // ------------------------------------------------------------ accounts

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
    if (username.length < 3) {
      return json({ error: "username minimal 3 karakter" }, 400);
    }
    if (username.length > 16) {
      return json({ error: "username maksimal 16 karakter" }, 400);
    }
    if (!validateUsername(username)) {
      return json({ error: "username hanya boleh huruf, angka, dan garis bawah" }, 400);
    }
    if (!validatePassword(password)) {
      return json({ error: "password minimal 4 karakter" }, 400);
    }
    const key = username.toLowerCase();
    if (await this.ctx.storage.get(`acct:${key}`)) {
      return json({ error: "username sudah dipakai" }, 409);
    }
    const salt = randomHex(16);
    const hash = await hashPassword(password, salt);
    const player = defaultPlayer();
    const account = { username, salt, hash, createdAt: Date.now(), player };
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
    if (!account) {
      return json({ error: "username tidak ditemukan" }, 401);
    }
    const hash = await hashPassword(password, account.salt);
    if (!timingSafeEqual(hash, account.hash)) {
      return json({ error: "password salah" }, 401);
    }
    normalizePlayer(account);
    await this.saveAccount(account);
    if (account.player.banned) {
      return json({ error: "akun kamu diblokir" }, 403);
    }
    const token = await this.issueToken(account);
    return json({ token, player: publicPlayer(account) });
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
    await this.ctx.storage.put(`tok:${token}`, {
      username: account.username,
      expiresAt: Date.now() + TOKEN_TTL_MS
    });
    return token;
  }

  async accountForToken(token) {
    if (!token) return null;
    const entry = await this.ctx.storage.get(`tok:${token}`);
    if (!entry || entry.expiresAt < Date.now()) return null;
    return this.getAccount(entry.username);
  }

  // ------------------------------------------------------------ websocket room

  async handleWebSocket(request, url) {
    if (request.headers.get("upgrade") !== "websocket") {
      return json({ error: "Expected websocket upgrade." }, 426);
    }
    const token = url.searchParams.get("token") || "";
    const account = await this.accountForToken(token);
    if (!account) {
      // Close right away with a clear signal; clients fall back to offline mode.
      return new Response("Unauthorized", { status: 401 });
    }
    normalizePlayer(account);
    if (account.player.banned) {
      return new Response("Forbidden", { status: 403 });
    }
    const pair = new WebSocketPair();
    const [client, server] = Object.values(pair);
    server.accept();
    const session = {
      username: account.username,
      gm: account.player.gm === true,
      x: 850,
      y: 1055,
      d: 1,
      a: 0,
      lastCatchAt: 0,
      lastMoveAt: 0,
      lastChatAt: 0
    };
    this.sessions.set(server, session);

    // Send the player, everyone else and the online count.
    const others = [];
    for (const [ws, s] of this.sessions) {
      if (ws === server) continue;
      others.push({ n: s.username, x: s.x, y: s.y, d: s.d, a: s.a, g: s.gm === true });
    }
    server.send(JSON.stringify({
      t: "welcome",
      you: publicPlayer(account),
      players: others,
      online: this.sessions.size
    }));
    this.dirty = true;

    server.addEventListener("message", (event) => {
      this.onMessage(server, event.data).catch(() => {
        try { server.send(JSON.stringify({ t: "sys", msg: "Ada gangguan kecil di server. Coba lagi ya." })); } catch {}
      });
    });
    const drop = () => {
      if (this.sessions.delete(server)) this.dirty = true;
    };
    server.addEventListener("close", drop);
    server.addEventListener("error", drop);
    return new Response(null, { status: 101, webSocket: client });
  }

  async onMessage(ws, raw) {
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
        session.x = clamp(Number(msg.x), 80, 1620);
        session.y = clamp(Number(msg.y), 310, 1230);
        session.d = msg.d === -1 ? -1 : 1;
        session.a = clampInt(msg.a, 0, 3);
        this.dirty = true;
        break;
      }
      case "cast":
        session.a = 1;
        this.dirty = true;
        break;
      case "catch":
        await this.onCatch(ws, session);
        break;
      case "sell":
        await this.onSell(ws);
        break;
      case "sync": {
        const account = await this.getAccount(session.username);
        if (account) ws.send(JSON.stringify({ t: "welcome", you: publicPlayer(account), players: [], online: this.sessions.size }));
        break;
      }
      case "say":
        await this.onSay(ws, session, msg);
        break;
      case "gm":
        await this.onGm(ws, session, msg);
        break;
      default:
        break;
    }
  }

  async onSay(ws, session, msg) {
    const text = String(msg.msg || "").replace(/\s+/g, " ").trim().slice(0, CHAT_MAX_LEN);
    if (!text) return;
    const now = Date.now();
    const account = await this.getAccount(session.username);
    if (!account) return;
    normalizePlayer(account);
    if (account.player.mutedUntil > now) {
      const mins = Math.ceil((account.player.mutedUntil - now) / 60000);
      ws.send(JSON.stringify({ t: "sys", msg: `Kamu sedang dibisukan oleh GM (${mins} menit lagi).` }));
      return;
    }
    if (now - session.lastChatAt < CHAT_COOLDOWN_MS) return;
    session.lastChatAt = now;
    this.broadcast({ t: "chat", from: account.username, gm: account.player.gm === true, msg: text });
  }

  async onGm(ws, session, msg) {
    if (session.gm !== true) {
      ws.send(JSON.stringify({ t: "gm_denied" }));
      return;
    }
    const action = String(msg.action || "");
    const targetName = String(msg.target || "").trim();
    const targetKey = targetName.toLowerCase();
    const now = Date.now();

    if (action === "list") {
      await this.sendGmList(ws);
      return;
    }
    if (!targetKey) {
      ws.send(JSON.stringify({ t: "sys", msg: "Pilih pemain dulu." }));
      return;
    }
    const target = await this.getAccount(targetKey);
    if (!target) {
      ws.send(JSON.stringify({ t: "sys", msg: "Pemain tidak ditemukan." }));
      await this.sendGmList(ws);
      return;
    }
    normalizePlayer(target);
    if (targetKey === session.username.toLowerCase() && action !== "mute" && action !== "unmute") {
      ws.send(JSON.stringify({ t: "sys", msg: "Tidak bisa dipakai ke akun sendiri." }));
      await this.sendGmList(ws);
      return;
    }

    switch (action) {
      case "kick": {
        for (const [sock, s] of [...this.sessions]) {
          if (s.username.toLowerCase() !== targetKey) continue;
          try { sock.send(JSON.stringify({ t: "sys", msg: "Kamu dikeluarkan dari kolam oleh GM." })); } catch {}
          try { sock.close(KICK_CLOSE_CODE, "kicked"); } catch {}
          this.sessions.delete(sock);
        }
        this.dirty = true;
        ws.send(JSON.stringify({ t: "sys", msg: `${target.username} dikeluarkan dari kolam.` }));
        break;
      }
      case "mute": {
        let minutes = Number(msg.minutes);
        if (!Number.isFinite(minutes)) minutes = MUTE_DEFAULT_MINUTES;
        minutes = Math.min(MUTE_MAX_MINUTES, Math.max(1, Math.round(minutes)));
        target.player.mutedUntil = now + minutes * 60000;
        await this.saveAccount(target);
        for (const [sock, s] of this.sessions) {
          if (s.username.toLowerCase() !== targetKey) continue;
          try { sock.send(JSON.stringify({ t: "sys", msg: `Kamu dibisukan oleh GM selama ${minutes} menit.` })); } catch {}
        }
        ws.send(JSON.stringify({ t: "sys", msg: `${target.username} dibisukan ${minutes} menit.` }));
        break;
      }
      case "unmute": {
        target.player.mutedUntil = 0;
        await this.saveAccount(target);
        for (const [sock, s] of this.sessions) {
          if (s.username.toLowerCase() !== targetKey) continue;
          try { sock.send(JSON.stringify({ t: "sys", msg: "Bisumu sudah dilepas oleh GM." })); } catch {}
        }
        ws.send(JSON.stringify({ t: "sys", msg: `Bisu ${target.username} dilepas.` }));
        break;
      }
      case "ban": {
        target.player.banned = true;
        await this.saveAccount(target);
        for (const [sock, s] of [...this.sessions]) {
          if (s.username.toLowerCase() !== targetKey) continue;
          try { sock.send(JSON.stringify({ t: "sys", msg: "akun kamu diblokir" })); } catch {}
          try { sock.close(KICK_CLOSE_CODE, "banned"); } catch {}
          this.sessions.delete(sock);
        }
        this.dirty = true;
        ws.send(JSON.stringify({ t: "sys", msg: `${target.username} diblokir.` }));
        break;
      }
      case "unban": {
        target.player.banned = false;
        await this.saveAccount(target);
        ws.send(JSON.stringify({ t: "sys", msg: `Blokir ${target.username} dilepas.` }));
        break;
      }
      default:
        ws.send(JSON.stringify({ t: "sys", msg: "Aksi tidak dikenal." }));
        break;
    }
    await this.sendGmList(ws);
  }

  async sendGmList(ws) {
    const now = Date.now();
    const online = new Map();
    for (const s of this.sessions.values()) online.set(s.username.toLowerCase(), s.username);
    const accounts = await this.ctx.storage.list({ prefix: "acct:" });
    const entries = [];
    for (const [key, account] of accounts) {
      if (!account || !account.username) continue;
      const player = account.player || {};
      const mutedUntil = Number(player.mutedUntil) || 0;
      const mutedMinutes = mutedUntil > now ? Math.ceil((mutedUntil - now) / 60000) : 0;
      const isOnline = online.has(key.replace(/^acct:/, "")) || online.has(account.username.toLowerCase());
      const banned = player.banned === true;
      if (!isOnline && !banned && mutedMinutes <= 0) continue;
      entries.push({
        n: account.username,
        online: isOnline,
        muted: mutedMinutes,
        banned
      });
    }
    entries.sort((a, b) => Number(b.online) - Number(a.online) || a.n.localeCompare(b.n));
    ws.send(JSON.stringify({ t: "gm_list", players: entries }));
  }

  async onCatch(ws, session) {
    const now = Date.now();
    if (now - session.lastCatchAt < CATCH_COOLDOWN_MS) {
      ws.send(JSON.stringify({ t: "catch_failed", msg: "Sabar dikit, pancingnya masih capek." }));
      return;
    }
    const account = await this.getAccount(session.username);
    if (!account) return;
    normalizePlayer(account);
    const player = account.player;
    if (player.basket.length >= basketCapacity(player.level)) {
      ws.send(JSON.stringify({ t: "catch_failed", msg: "Keranjang penuh, bro. Jual dulu ah." }));
      return;
    }
    session.lastCatchAt = now;
    const fish = rollFish(player.level);
    addCatch(player, fish);
    const before = player.level;
    applyXp(player, fish.xp);
    player.title = titleFor(player.level);
    await this.saveAccount(account);
    ws.send(JSON.stringify({ t: "caught", fish, player: publicPlayer(account) }));
    if (player.level > before) {
      this.broadcast({ t: "sys", msg: `${account.username} naik ke Lv ${player.level}!` });
    }
  }

  async onSell(ws) {
    const account = await this.getAccount(this.sessions.get(ws)?.username);
    if (!account) return;
    normalizePlayer(account);
    const amount = sellBasket(account.player);
    await this.saveAccount(account);
    ws.send(JSON.stringify({ t: "sold", amount, player: publicPlayer(account) }));
  }

  broadcast(payload) {
    const text = JSON.stringify(payload);
    for (const ws of this.sessions.keys()) {
      try { ws.send(text); } catch {}
    }
  }

  tick() {
    if (!this.dirty) return;
    this.dirty = false;
    if (this.sessions.size === 0) return;
    const players = [];
    for (const s of this.sessions.values()) {
      players.push({ n: s.username, x: s.x, y: s.y, d: s.d, a: s.a, g: s.gm === true });
    }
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
export const __test__ = { validateFish };
