import test from "node:test";
import assert from "node:assert/strict";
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
  validateUsername,
  xpForNext
} from "../src/game.js";

function seeded(seed) {
  let s = seed >>> 0;
  return () => {
    s = (s * 1664525 + 1013904223) >>> 0;
    return s / 4294967296;
  };
}

test("new player starts with nothing but a rod and bait", () => {
  const p = defaultPlayer();
  assert.equal(p.level, 1);
  assert.equal(p.xp, 0);
  assert.equal(p.money, 0);
  assert.deepEqual(p.basket, []);
  assert.equal(p.items["Umpan Cacing"], 20);
  assert.equal(p.items["Joran Bambu"], 1);
  assert.equal(p.partner, null);
  assert.equal(p.gm, false);
  assert.equal(p.mutedUntil, 0);
  assert.equal(p.banned, false);
});

test("the owner username is recognized without regard to case", () => {
  assert.ok(isOwnerName("Ko_Tetsoe"));
  assert.ok(isOwnerName("ko_tetsoe"));
  assert.ok(isOwnerName("KO_TETSOE"));
  assert.ok(!isOwnerName("Ko_Tetsoe2"));
  assert.ok(!isOwnerName("Budi_01"));
  assert.ok(!isOwnerName(""));
  assert.ok(!isOwnerName(null));
});

test("usernames are 3-16 letters, digits or underscore", () => {
  assert.ok(validateUsername("Budi_01"));
  assert.ok(validateUsername("Pemancing09"));
  assert.ok(!validateUsername("ab"));
  assert.ok(!validateUsername("nama yang ada spasi"));
  assert.ok(!validateUsername("nama-terlalu-panjang-sekali"));
  assert.ok(!validateUsername(""));
});

test("level up carries leftover xp", () => {
  const p = defaultPlayer();
  const gained = applyXp(p, xpForNext(1) + 7);
  assert.equal(gained, 1);
  assert.equal(p.level, 2);
  assert.equal(p.xp, 7);
});

test("basket fills up to capacity then refuses fish", () => {
  const p = defaultPlayer();
  const fish = { species: "guppy", name: "Guppy Kecil", weightKg: 0.1, value: 15, xp: 8, rarity: "Umum" };
  for (let i = 0; i < basketCapacity(1); i++) assert.ok(addCatch(p, fish));
  assert.equal(p.basket.length, basketCapacity(1));
  assert.ok(!addCatch(p, fish));
});

test("selling adds money and empties the basket", () => {
  const p = defaultPlayer();
  p.basket.push({ species: "guppy", name: "Guppy Kecil", weightKg: 0.1, value: 15, xp: 8, rarity: "Umum" });
  p.basket.push({ species: "tompel", name: "Ikan Tompel", weightKg: 0.5, value: 30, xp: 14, rarity: "Umum" });
  assert.equal(sellBasket(p), 45);
  assert.equal(p.money, 45);
  assert.equal(p.basket.length, 0);
  assert.equal(sellBasket(p), 0);
  assert.equal(p.money, 45);
});

test("fish rolls respect level unlocks and price ranges", () => {
  const rng = seeded(42);
  for (let i = 0; i < 500; i++) {
    const fish = rollFish(1, rng);
    const sp = FISH.find((f) => f.id === fish.species);
    assert.ok(sp.minLevel <= 1);
    assert.ok(fish.value >= sp.minPrice && fish.value <= sp.maxPrice);
    assert.ok(fish.weightKg >= sp.minKg - 0.01 && fish.weightKg <= sp.maxKg + 0.01);
    assert.equal(validateFish(fish), null);
  }
});

test("high levels can roll the legendary fish", () => {
  const rng = seeded(7);
  const seen = new Set();
  for (let i = 0; i < 4000; i++) seen.add(rollFish(10, rng).species);
  assert.ok(seen.has("hiu"));
  assert.ok(seen.has("badut"));
  assert.ok(!seen.has("dragon"));
});

test("tampered fish payloads are rejected", () => {
  assert.equal(validateFish(null), "Ikan tidak valid.");
  assert.match(validateFish({ species: "hiu", name: "Hiu Kolam Perkoro", weightKg: 9, value: 999999, xp: 160, rarity: "Legendaris" }), /Harga/);
  assert.match(validateFish({ species: "guppy", name: "Ikan Palsu", weightKg: 0.1, value: 15, xp: 8, rarity: "Umum" }), /tidak cocok/);
  assert.match(validateFish({ species: "naga", name: "Naga", weightKg: 1, value: 10, xp: 1, rarity: "Umum" }), /tidak dikenal/);
});

test("titles follow the level brackets", () => {
  assert.equal(titleFor(1), "Pemancing Pemula");
  assert.equal(titleFor(3), "Pemancing Kampung");
  assert.equal(titleFor(6), "Jago Nyemplung");
  assert.equal(titleFor(10), "Raja Kolam");
});
