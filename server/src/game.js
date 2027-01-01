// Shared game rules for Mancing Perkoro. Mirrors app/.../game/FishTable.kt and Progression.kt.
// This file has no Cloudflare imports so it can be tested with plain Node.

export const FISH = [
  { id: "ubur", name: "Ubur-ubur", minLevel: 1, weight: 10, minKg: 0.2, maxKg: 0.9, minPrice: 6, maxPrice: 12, xp: 5, rarity: "Umum" },
  { id: "guppy", name: "Guppy Kecil", minLevel: 1, weight: 30, minKg: 0.05, maxKg: 0.25, minPrice: 14, maxPrice: 22, xp: 8, rarity: "Umum" },
  { id: "tompel", name: "Ikan Tompel", minLevel: 1, weight: 26, minKg: 0.3, maxKg: 0.9, minPrice: 26, maxPrice: 40, xp: 14, rarity: "Umum" },
  { id: "merah", name: "Ikan Merah", minLevel: 2, weight: 16, minKg: 0.4, maxKg: 1.2, minPrice: 42, maxPrice: 64, xp: 20, rarity: "Umum" },
  { id: "cendro", name: "Ikan Cendro", minLevel: 3, weight: 10, minKg: 0.5, maxKg: 1.4, minPrice: 58, maxPrice: 84, xp: 26, rarity: "Umum" },
  { id: "badut", name: "Ikan Badut", minLevel: 4, weight: 6, minKg: 0.6, maxKg: 1.6, minPrice: 90, maxPrice: 130, xp: 40, rarity: "Langka" },
  { id: "todak", name: "Ikan Todak", minLevel: 6, weight: 3, minKg: 2.0, maxKg: 6.5, minPrice: 180, maxPrice: 260, xp: 75, rarity: "Langka" },
  { id: "gabus", name: "Ikan Gabus Galak", minLevel: 8, weight: 2, minKg: 2.5, maxKg: 7.5, minPrice: 240, maxPrice: 340, xp: 95, rarity: "Langka" },
  { id: "hiu", name: "Hiu Kolam Perkoro", minLevel: 10, weight: 1, minKg: 8.0, maxKg: 22.0, minPrice: 500, maxPrice: 820, xp: 160, rarity: "Legendaris" }
];

export const USERNAME_RE = /^[A-Za-z0-9_]{3,16}$/;
export const BASKET_BASE = 8;

// The pond owner's account is recognized by its username alone.
const OWNER_USERNAME = "ko_tetsoe";

export function isOwnerName(name) {
  return typeof name === "string" && name.trim().toLowerCase() === OWNER_USERNAME;
}

export function xpForNext(level) {
  return 60 + (level - 1) * 45;
}

export function titleFor(level) {
  if (level >= 10) return "Raja Kolam";
  if (level >= 6) return "Jago Nyemplung";
  if (level >= 3) return "Pemancing Kampung";
  return "Pemancing Pemula";
}

export function basketCapacity(level) {
  return BASKET_BASE + (level - 1) * 2;
}

export function defaultPlayer() {
  return {
    level: 1,
    xp: 0,
    money: 0,
    basket: [],
    items: { "Umpan Cacing": 20, "Joran Bambu": 1 },
    rodName: "Joran Bambu",
    gm: false,
    mutedUntil: 0,
    banned: false,
    // Fields kept on the server for later milestones.
    farm: { plots: [], level: 1, xp: 0 },
    house: { items: [], wallpaper: "default", floor: "default" },
    look: { gender: "pria", shirt: 0, pants: 0, hair: 0, face: 0 },
    friends: [],
    partner: null,
    title: ""
  };
}

export function validateUsername(name) {
  return typeof name === "string" && USERNAME_RE.test(name);
}

/** Returns null when the fish is valid, otherwise an error message. */
export function validateFish(fish) {
  if (!fish || typeof fish !== "object") return "Ikan tidak valid.";
  const sp = FISH.find((f) => f.id === fish.species);
  if (!sp) return "Jenis ikan tidak dikenal.";
  if (fish.name !== sp.name || fish.rarity !== sp.rarity || fish.xp !== sp.xp) return "Data ikan tidak cocok.";
  if (typeof fish.value !== "number" || fish.value < sp.minPrice || fish.value > sp.maxPrice) return "Harga ikan tidak wajar.";
  if (typeof fish.weightKg !== "number" || fish.weightKg < sp.minKg - 0.01 || fish.weightKg > sp.maxKg + 0.01) return "Berat ikan tidak wajar.";
  return null;
}

export function rollFish(level, rng = Math.random) {
  const pool = FISH.filter((f) => f.minLevel <= level);
  const weights = pool.map((f) => f.weight * (1 + Math.max(0, level - f.minLevel) * 0.05));
  const total = weights.reduce((a, b) => a + b, 0);
  let pick = rng() * total;
  let chosen = pool[pool.length - 1];
  for (let i = 0; i < pool.length; i++) {
    pick -= weights[i];
    if (pick <= 0) {
      chosen = pool[i];
      break;
    }
  }
  const kg = chosen.minKg + rng() * (chosen.maxKg - chosen.minKg);
  const value = chosen.minPrice + Math.floor(rng() * (chosen.maxPrice - chosen.minPrice + 1));
  return {
    species: chosen.id,
    name: chosen.name,
    weightKg: Math.round(kg * 100) / 100,
    value,
    xp: chosen.xp,
    rarity: chosen.rarity
  };
}

/** Adds XP to a player in place and returns the number of levels gained. */
export function applyXp(player, gained) {
  player.xp += gained;
  let levels = 0;
  while (player.xp >= xpForNext(player.level)) {
    player.xp -= xpForNext(player.level);
    player.level += 1;
    levels += 1;
  }
  return levels;
}

export function addCatch(player, fish) {
  if (player.basket.length >= basketCapacity(player.level)) return false;
  player.basket.push(fish);
  return true;
}

export function sellBasket(player) {
  const total = player.basket.reduce((sum, f) => sum + f.value, 0);
  player.basket = [];
  player.money += total;
  return total;
}
