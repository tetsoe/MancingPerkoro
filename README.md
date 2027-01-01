# Mancing Perkoro

An online 2.5D fishing and village life game for Android, built in native Kotlin.
Players sign in, walk around a small pixel-art world, fish in five pond areas, chat
with others, make friends, decorate a house, grow crops, keep animals and shop for
rods, clothes, hair, faces and furniture. The game text is written in casual Indonesian.

## Features

- Eight maps on Cloudflare Workers + Durable Objects (Asia-Pacific region):
  **Pusat Kota** (town with shop doors and gates), **Kolam 1-5** (pond areas with
  different fish and minimum fishing levels), **Ladang** (farm with nine plots and an
  animal pen) and **Rumah** (house interior with wallpaper, floor and placed furniture).
  Each pond area is its own room with its own players. Map and position are stored on
  the server.
- Main menu after login: Profil, Teman, Chat, Peta/Area, Keranjang, Gudang, Toko,
  Pengaturan and Keluar. The game never jumps straight into the pond; reopen the app
  and you land on the login or main menu screen.
- Back navigation everywhere: back closes the open panel, then returns to the main
  menu, where a **Keluar aplikasi?** dialog asks before the app closes. **Keluar** in
  the main menu signs out.
- Full fishing loop: walk, cast, wait for the bite, reel the fish in. Nine fish species
  across the five pond areas, XP, levels, titles, a basket that grows with level, and
  selling the catch for money.
- Three rods, three baits, shirts, hairstyles and faces (Ganti Pakaian, Ganti Rambut,
  Ganti Wajah), furniture, wallpapers and floors in the shop. Buy with money, equip
  what you own.
- Friends: search players, send and answer friend requests, open a friend profile, DM
  with unread counts, visit a friend to see their map.
- Relationships: propose to a friend, accept or reject, a rejection notice for the
  sender, one partner at a time, break up, partner shown on the profile.
- Farm: buy seeds, plant, water and harvest three crops with real-time growth. Animal
  pen: buy a goat, feed it and collect milk after its cycle.
- House: buy furniture and place or remove it in your room; change wallpaper and floor.
- Chat bubbles over players' heads for about five seconds, a chat history panel, and
  direct messages. Messages go through the server and are rate limited.
- Lightweight offline fallback: if the server cannot be reached the world still opens
  with a local save and syncs after the next sign in.
- Landscape only, edge-anchored HUD scaled from screen height, notch and cutout safe.
- All visuals come from PNG image assets (world tiles, buildings, characters, icons,
  panels, badges); code only positions, moves and composes them and draws text.
  No shapes, gradients or paths are drawn in code.
- APK built and published to GitHub Releases by GitHub Actions.

## Download

Get the latest APK from the [Releases](../../releases) page: `MancingPerkoro.apk`.
Minimum Android 8.0 (API 28), target SDK 35, package `com.mancingperkoro.game`.
The only permissions are internet access and network state.

## How to play

- Tap **Masuk** on the main menu to enter the world. Drag the left side of the screen
  to walk. Tap the map name at the top-left to open the area picker and switch pond
  areas (locked areas need a higher fishing level).
- In town, walk to a shop door and tap it to open the shop. Gates at the map edges
  have name labels and take you to the pond, the farm or your house.
- On the pond, tap **Lempar** to cast. When the float splashes, tap **TARIK!** before
  the window closes, then tap **REEL!** until the bar fills.
- Open **Keranjang** to see your catch and **Jual Semua** to turn fish into money.
- Open **Gudang** to see stored fish and items. **Toko** sells rods, bait, looks,
  furniture, seeds and animals.
- **Teman** for friends, requests and proposals; **Chat** for the chat history and DMs;
  **Peta/Area** for the map list and gates; **Profil** for your stats, title and look;
  **Pengaturan** for settings and credits.

## Account and server

The app connects to the Mancing Perkoro server at
`https://mancing-perkoro-server.mancingperkoro.workers.dev`. That address is built into
the app, so players do not need to enter anything. On first launch they type a username
and a password, then press **Daftar**. On later launches they press **Login**.

Account rules:

- Username: 3 to 16 characters, only letters, digits and underscore. Each username can
  be used once, regardless of letter case.
- Password: at least 4 characters.
- No email, no verification step and no other fields.

The server is a single Cloudflare Worker with two Durable Object classes: one account
room (`PondRoom`, binding `ROOM`) that keeps accounts, password hashes, tokens and all
player data (level, XP, money, basket, items, rods, looks, farm, animals, house,
friends, partner, title, map and position), and one room per map (`MapRoom`, binding
`MAPROOM`) that handles presence, movement, chat broadcast and fishing. Fish rolls, XP,
growth times, prices and selling are decided on the server, so a modified client
cannot create fish or money. The economy has no coin purchase, top-up, recharge,
daily bonus or cash gift.

### Run the server locally

```bash
cd server
npm install
npx wrangler dev                                # http://127.0.0.1:8787
```

### Deploy the server

Use your own Cloudflare account. Never put tokens, passwords or private server
addresses in the repository.

```bash
cd server
npm install
export CLOUDFLARE_API_TOKEN=...        # your own shell only
export CLOUDFLARE_ACCOUNT_ID=...
npx wrangler deploy
```

`wrangler.toml` declares the `MAPROOM` Durable Object binding and a v2 migration, so
the first deploy of v0.2.0 creates the map rooms automatically. Existing accounts and
the existing account room are kept. `scripts/deploy-server.sh` does the deploy after
the two variables are exported.

To point a local build at another server, change `defaultServerUrl` in
`app/build.gradle.kts` before building.

## Build from source

Requirements: JDK 17, Android SDK with platform 35 and build tools 35, Gradle 8.9.

```bash
gradle --no-daemon testDebugUnitTest     # unit, layout and screenshot tests
gradle --no-daemon assembleRelease       # app/build/outputs/apk/release/app-release.apk
cd server && npm test                    # server rule tests
```

The screenshot tests render the real game view and login screen with Robolectric at
1280x720, 1520x720 (left cutout 84 px), 1600x720 (right cutout 88 px) and 2340x1080
(left cutout 100 px). They cover the main menu, town, pond, farm, house and every
panel and dialog. They check that every HUD element, panel and button stays inside the
safe area without text overlap, and write PNGs to `app/build/screenshots`. The release
workflow uploads the PNGs as the `layout-screenshots` artifact on each run.

The game has not been tested on a physical phone yet. Touch feel, frame rate and data
use on a Realme 3 still need a hands-on run with the release APK.

## Project layout

```
app/                     Android app (Kotlin, no web view, no heavy engine)
  src/main/java/com/mancingperkoro/game/
    game/                Fish table, progression rules, fishing state machine
    model/               Player state and wire models
    net/                 HTTPS account API, WebSocket room client, session
    render/              Map background painter and PNG asset loader
    world/               Maps, areas, gates, shops, walkable areas and item catalog
    ui/                  Login screen, game activity and full-screen game view
  src/main/assets/art/   CC0 artwork (see THIRD_PARTY_ASSETS.md)
  src/main/assets/kit/   UI, icon, tile, building and decoration kit
  src/test/java/         Unit, layout and screenshot tests (Robolectric)
server/                  Cloudflare Worker + Durable Object rooms
  src/index.js           Worker routing, accounts, tokens, map rooms, WebSocket
  src/game.js            Game rules shared with the app and the Node tests
  test/                  Node test suite
.github/workflows/       GitHub Actions release workflow
scripts/deploy-server.sh Helper to deploy the Worker
```

## Roadmap

Each milestone ends with a tagged release and an APK on the Releases page.

### v0.1.0 - First pond (done)

- App skeleton, login and registration, one pond room, walking, fishing, XP and level,
  basket, selling, storage, online presence of other players.

### v0.1.1 - Simple sign in (done)

- Register with username and password only. No other fields, no terms check.
- Server address built into the app.

### v0.1.2 - Pond chat and moderation (done)

- Pond chat, player profiles and moderation tools checked on the server.

### v0.2.0 - Village world (done)

- Main menu, back navigation and exit dialog; no auto-enter on launch.
- Eight maps: five pond areas with separate rooms, town with shop doors and gates,
  farm with plots and animal pen, house interior.
- Asset-based panels and icons, chat bubbles over heads, chat history, friends and DMs,
  relationships, shop, looks, titles, farm, animals, house decoration, credits.
- Map and position saved on the server.

### v0.3.0 - Trading and ranking

- Trading and sending items, sending money to other players.
- Leaderboards for highest fishing level, most money, best farming. Titles shown on
  profiles and in chat.

### v0.4.0 - Deeper farm

- More animals (chickens, cows, pigs, dogs), fertiliser, pesticide, herbicide,
  vitamins, flowers that can fall off, a big old tree in the field, wood, and thieves
  who can steal the harvest. Extra farm plots.

### v1.0.0 - Stability

- Performance on low-end phones (Realme 3 class), reconnect handling, screen scaling,
  anti-spam, backups and regression tests.

## License

MIT, see [LICENSE](LICENSE). Third-party artwork keeps its own license; see
[THIRD_PARTY_ASSETS.md](THIRD_PARTY_ASSETS.md).
