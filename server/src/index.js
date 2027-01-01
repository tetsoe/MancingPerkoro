// Mancing Perkoro server: one Worker, one Durable Object per pond.
// All player data lives in the Durable Object storage, so the game is online-first.
import { DurableObject } from "cloudflare:workers";
import {
  FISH,
  RESERVED_NAME,
  addCatch,
  applyXp,
  basketCapacity,
  defaultPlayer,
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
  return typeof password === "string" && password.length >= 6 && password.length <= 64;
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
    const gmCode = String(body.gmCode || "");
    if (!validateUsername(username)) {
      return json({ error: "Nama pancing 3-16 karakter, cuma huruf, angka, dan underscore." }, 400);
    }
    if (!validatePassword(password)) {
      return json({ error: "Sandi minimal 6 karakter ya." }, 400);
    }
    if (body.acceptTerms !== true) {
      return json({ error: "Syarat dan ketentuan harus disetujui dulu." }, 400);
    }
    const key = username.toLowerCase();
    if (await this.ctx.storage.get(`acct:${key}`)) {
      return json({ error: "Nama itu udah dipakai. Coba nama lain ya." }, 409);
    }
    const isOwnerName = key === RESERVED_NAME;
    if (isOwnerName) {
      const expected = this.env.GM_PASSWORD;
      if (!expected || !timingSafeEqual(gmCode, expected)) {
        return json({ error: "Nama Ko_Tetsoe khusus pemilik. Masukin kode GM yang benar." }, 403);
      }
    }
    const salt = randomHex(16);
    const hash = await hashPassword(password, salt);
    const player = defaultPlayer();
    player.gm = isOwnerName;
    const account = { username, salt, hash, createdAt: Date.now(), player };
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
      return json({ error: "Nama atau sandi salah." }, 401);
    }
    const hash = await hashPassword(password, account.salt);
    if (!timingSafeEqual(hash, account.hash)) {
      return json({ error: "Nama atau sandi salah." }, 401);
    }
    if (account.player.banned) {
      return json({ error: "Akun ini dibanned. Hubungi GM kalau merasa salah." }, 403);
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
    if (!account || account.player.banned) {
      // Close right away with a clear signal; clients fall back to offline mode.
      return new Response("Unauthorized", { status: 401 });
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
      const acc = await this.getAccount(s.username);
      if (acc) others.push({ n: s.username, x: s.x, y: s.y, d: s.d, a: s.a, g: acc.player.gm === true });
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
      case "say": {
        // World and friend chat arrive in milestone 5; keep a simple rate limit now.
        const now = Date.now();
        if (now - session.lastChatAt < 1500) return;
        session.lastChatAt = now;
        break;
      }
      default:
        break;
    }
  }

  async onCatch(ws, session) {
    const now = Date.now();
    if (now - session.lastCatchAt < CATCH_COOLDOWN_MS) {
      ws.send(JSON.stringify({ t: "catch_failed", msg: "Sabar dikit, pancingnya masih capek." }));
      return;
    }
    const account = await this.getAccount(session.username);
    if (!account || account.player.banned) return;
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
      players.push({ n: s.username, x: s.x, y: s.y, d: s.d, a: s.a, g: s.gm });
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
export const __test__ = { validateFish, RESERVED_NAME };
