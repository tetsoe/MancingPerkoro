// Shared game rules for Mancing Perkoro v0.2.0. Mirrors the client tables.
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

// Five pond areas. Each area is its own room (Durable Object id) with its own fish and level.
export const AREAS = [
  { id: "kolam-1", name: "Kolam 1 - Pemula", minLevel: 1, fish: ["ubur", "guppy", "tompel"] },
  { id: "kolam-2", name: "Kolam 2 - Sungai", minLevel: 2, fish: ["guppy", "tompel", "merah"] },
  { id: "kolam-3", name: "Kolam 3 - Danau", minLevel: 4, fish: ["merah", "cendro", "badut"] },
  { id: "kolam-4", name: "Kolam 4 - Laut", minLevel: 6, fish: ["badut", "todak", "gabus"] },
  { id: "kolam-5", name: "Kolam 5 - Legenda", minLevel: 10, fish: ["todak", "gabus", "hiu"] }
];

export const MAP_IDS = ["kolam-1", "kolam-2", "kolam-3", "kolam-4", "kolam-5", "kota", "ladang", "rumah"];

export const TITLES = [
  { level: 0, name: "" },
  { level: 1, name: "Pemancing Pemula" },
  { level: 3, name: "Pemancing Kampung" },
  { level: 6, name: "Jago Nyemplung" },
  { level: 10, name: "Raja Kolam" }
];

export const CATALOG = {
  rods: [
    { id: "bambu", name: "Joran Bambu", price: 0 },
    { id: "karbon", name: "Joran Karbon", price: 300 },
    { id: "emas", name: "Joran Emas", price: 900 }
  ],
  bait: [
    { id: "cacing", name: "Umpan Cacing", price: 5 },
    { id: "udang", name: "Umpan Udang", price: 15 },
    { id: "kilat", name: "Umpan Kilat", price: 40 }
  ],
  shirts: [
    { id: "kaos", name: "Kaos Polos", price: 0 },
    { id: "biru", name: "Baju Biru", price: 80 },
    { id: "kuning", name: "Baju Kuning", price: 160 }
  ],
  hairs: [
    { id: "pendek", name: "Rambut Pendek", price: 0 },
    { id: "ikal", name: "Rambut Ikal", price: 60 },
    { id: "panjang", name: "Rambut Panjang", price: 120 },
    { id: "jambul", name: "Rambut Jambul", price: 200 }
  ],
  faces: [
    { id: "bulat", name: "Wajah Bulat", price: 0 },
    { id: "ceria", name: "Wajah Ceria", price: 60 },
    { id: "kalem", name: "Wajah Kalem", price: 120 },
    { id: "tegas", name: "Wajah Tegas", price: 180 }
  ],
  furniture: [
    { id: "kasur", name: "Kasur", price: 120, tile: 96 },
    { id: "meja", name: "Meja", price: 80, tile: 104 },
    { id: "kursi", name: "Kursi", price: 40, tile: 92 },
    { id: "lemari", name: "Lemari", price: 150, tile: 54 },
    { id: "tanaman", name: "Pot Bunga", price: 50, tile: 86 },
    { id: "lampu", name: "Lampu Taman", price: 70, tile: 51 },
    { id: "rak", name: "Rak Putih", price: 110, tile: 56 },
    { id: "jam", name: "Jam Dinding", price: 60, tile: 44 }
  ],
  wallpapers: [
    { id: "polos", name: "Dinding Krem", price: 0, tile: 93 },
    { id: "kayu", name: "Dinding Kayu", price: 100, tile: 16 },
    { id: "bunga", name: "Dinding Bunga", price: 140, tile: 11 },
    { id: "hijau", name: "Dinding Hijau", price: 120, tile: 57 }
  ],
  floors: [
    { id: "kayu", name: "Lantai Kayu", price: 0, tile: 16 },
    { id: "keramik", name: "Lantai Keramik", price: 100, tile: 1 },
    { id: "batu", name: "Lantai Batu", price: 120, tile: 80 },
    { id: "pasir", name: "Lantai Pasir", price: 80, tile: 100 }
  ],
  seeds: [
    { id: "cabai", name: "Bibit Cabai", price: 20, growMs: 30000, label: "Cabai", sell: 50 },
    { id: "jagung", name: "Bibit Jagung", price: 35, growMs: 60000, label: "Jagung", sell: 90 },
    { id: "semangka", name: "Bibit Semangka", price: 60, growMs: 120000, label: "Semangka", sell: 180 }
  ],
  animals: [
    { id: "kambing", name: "Kambing", price: 250, feedCost: 10, product: "Susu Kambing", productPrice: 60, cycleMs: 60000 }
  ]
};

export const FARM_PLOTS = 9;
export const MAX_ANIMALS = 4;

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

export function areaFor(mapId) {
  return AREAS.find((a) => a.id === mapId) || null;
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
    map: "kota",
    x: 800,
    y: 560,
    look: { shirt: "kaos", hair: "pendek", face: "bulat" },
    owned: {
      rods: ["bambu"],
      shirts: ["kaos"],
      hairs: ["pendek"],
      faces: ["bulat"],
      wallpapers: ["polos"],
      floors: ["kayu"],
      furniture: []
    },
    house: { items: [], placed: [], wallpaper: "polos", floor: "kayu" },
    farm: { plots: Array(FARM_PLOTS).fill(null) },
    animals: [],
    produce: {},
    storageFish: [],
    friends: [],
    requests: [],
    sent: [],
    proposals: [],
    partner: null,
    title: "",
    notices: []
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

/** Rolls a fish from the area's fish list. Falls back to the global pond table. */
export function rollFish(level, rng = Math.random, areaId = null) {
  const area = areaId ? areaFor(areaId) : null;
  const base = area ? FISH.filter((f) => area.fish.includes(f.id)) : FISH;
  let pool = base.filter((f) => f.minLevel <= level);
  if (pool.length === 0) pool = FISH.filter((f) => f.minLevel <= level);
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

function findItem(list, id) {
  return (list || []).find((i) => i.id === id) || null;
}

/** Catalog entry for a shop kind and id. */
export function catalogEntry(kind, id) {
  const list = CATALOG[kind];
  if (!list) return null;
  return findItem(list, id);
}

/** Price of a produce item by its label, used when selling harvest. */
export function producePrice(label) {
  const seed = CATALOG.seeds.find((s) => s.label === label);
  if (seed) return seed.sell;
  const animal = CATALOG.animals.find((a) => a.product === label);
  if (animal) return animal.productPrice;
  return 0;
}

/**
 * Applies a single-player shop, farm, house, look or title action to the player in place.
 * Returns { ok: true, ...extras } or { ok: false, error }.
 */
export function applyPlayerAction(player, action, now = Date.now()) {
  const type = String(action.action || "");
  const fail = (error) => ({ ok: false, error });
  const done = (extra = {}) => ({ ok: true, ...extra });

  if (type === "buy") {
    const kind = String(action.kind || "");
    const entry = catalogEntry(kind, String(action.id || ""));
    if (!entry) return fail("Barang tidak ditemukan.");
    if (player.money < entry.price) return fail("Uangmu belum cukup.");
    if (kind === "bait" || kind === "seeds") {
      player.money -= entry.price;
      player.items[entry.name] = (player.items[entry.name] || 0) + 1;
      return done();
    }
    if (kind === "animals") {
      if (player.animals.length >= MAX_ANIMALS) return fail("Kandang sudah penuh.");
      player.money -= entry.price;
      player.animals.push({ kind: entry.id, name: entry.name, fed: false, readyAt: 0 });
      return done();
    }
    const ownedKey = kind === "furniture" ? "furniture" : kind;
    const owned = player.owned[ownedKey];
    if (!Array.isArray(owned)) return fail("Barang tidak ditemukan.");
    if (owned.includes(entry.id)) return fail("Sudah kamu punya.");
    player.money -= entry.price;
    owned.push(entry.id);
    if (kind === "furniture") player.house.items.push(entry.id);
    return done();
  }

  if (type === "equip") {
    const kind = String(action.kind || "");
    const id = String(action.id || "");
    const entry = catalogEntry(kind, id);
    if (!entry) return fail("Barang tidak ditemukan.");
    if (!player.owned[kind] || !player.owned[kind].includes(id)) return fail("Kamu belum punya barang itu.");
    if (kind === "shirts") player.look.shirt = id;
    else if (kind === "hairs") player.look.hair = id;
    else if (kind === "faces") player.look.face = id;
    else if (kind === "rods") {
      player.rodName = entry.name;
      player.items["Joran Bambu"] = 0;
    } else if (kind === "wallpapers") player.house.wallpaper = id;
    else if (kind === "floors") player.house.floor = id;
    else return fail("Tidak bisa dipakai.");
    return done();
  }

  if (type === "setTitle") {
    const title = String(action.title || "");
    if (title !== "") {
      const found = TITLES.find((t) => t.name === title && t.level <= player.level);
      if (!found) return fail("Title belum terbuka.");
    }
    player.title = title;
    return done();
  }

  if (type === "farmPlant") {
    const plot = Number(action.plot);
    const seedId = String(action.seed || "");
    const seed = catalogEntry("seeds", seedId);
    if (!seed) return fail("Bibit tidak ditemukan.");
    if (!Number.isInteger(plot) || plot < 0 || plot >= FARM_PLOTS) return fail("Petak tidak valid.");
    if (player.farm.plots[plot]) return fail("Petak ini sudah ditanami.");
    if ((player.items[seed.name] || 0) <= 0) return fail("Bibit habis. Beli di toko.");
    player.items[seed.name] -= 1;
    player.farm.plots[plot] = { seed: seedId, plantedAt: now, wateredAt: 0 };
    return done();
  }

  if (type === "farmWater") {
    const plot = Number(action.plot);
    const p = player.farm.plots[plot];
    if (!p) return fail("Belum ada tanaman.");
    p.wateredAt = now;
    return done();
  }

  if (type === "farmHarvest") {
    const plot = Number(action.plot);
    const p = player.farm.plots[plot];
    if (!p) return fail("Belum ada tanaman.");
    const seed = catalogEntry("seeds", p.seed);
    if (!seed) return fail("Tanaman tidak dikenal.");
    if (!p.wateredAt) return fail("Siram dulu tanamannya.");
    if (now - p.plantedAt < seed.growMs) return fail("Tanaman belum matang.");
    player.farm.plots[plot] = null;
    player.produce[seed.label] = (player.produce[seed.label] || 0) + 1;
    return done();
  }

  if (type === "animalFeed") {
    const index = Number(action.index);
    const animal = player.animals[index];
    if (!animal) return fail("Hewan tidak ditemukan.");
    const entry = catalogEntry("animals", animal.kind);
    if (!entry) return fail("Hewan tidak dikenal.");
    if (animal.fed && now < animal.readyAt) return fail("Hewan ini masih berproduksi.");
    if (player.money < entry.feedCost) return fail("Uangmu belum cukup untuk pakan.");
    player.money -= entry.feedCost;
    animal.fed = true;
    animal.readyAt = now + entry.cycleMs;
    return done();
  }

  if (type === "animalCollect") {
    const index = Number(action.index);
    const animal = player.animals[index];
    if (!animal) return fail("Hewan tidak ditemukan.");
    const entry = catalogEntry("animals", animal.kind);
    if (!entry) return fail("Hewan tidak dikenal.");
    if (!animal.fed) return fail("Beri makan dulu hewannya.");
    if (now < animal.readyAt) return fail("Hasil ternak belum siap.");
    animal.fed = false;
    animal.readyAt = 0;
    player.produce[entry.product] = (player.produce[entry.product] || 0) + 1;
    return done();
  }

  if (type === "sellProduce") {
    let total = 0;
    for (const [label, count] of Object.entries(player.produce)) {
      total += producePrice(label) * Number(count || 0);
    }
    if (total <= 0) return fail("Belum ada hasil panen untuk dijual.");
    player.produce = {};
    player.money += total;
    return done({ amount: total });
  }

  if (type === "storeBasket") {
    if (player.basket.length === 0) return fail("Keranjang masih kosong.");
    player.storageFish.push(...player.basket);
    player.basket = [];
    return done();
  }

  if (type === "sellStorage") {
    const total = player.storageFish.reduce((sum, f) => sum + f.value, 0);
    if (total <= 0) return fail("Gudang belum ada ikan.");
    player.storageFish = [];
    player.money += total;
    return done({ amount: total });
  }

  if (type === "housePlace") {
    const id = String(action.id || "");
    if (!player.owned.furniture.includes(id)) return fail("Perabot belum dimiliki.");
    if (player.house.placed.includes(id)) return fail("Perabot sudah dipasang.");
    if (player.house.placed.length >= 6) return fail("Ruang rumah sudah penuh.");
    player.house.placed.push(id);
    return done();
  }

  if (type === "houseRemove") {
    const id = String(action.id || "");
    if (!player.house.placed.includes(id)) return fail("Perabot tidak terpasang.");
    player.house.placed = player.house.placed.filter((x) => x !== id);
    return done();
  }

  return fail("Aksi tidak dikenal.");
}
