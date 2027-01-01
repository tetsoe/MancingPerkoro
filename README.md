# Mancing Perkoro

An online 2.5D fishing game for Android, built in native Kotlin. Players share one pond,
walk the wooden dock, cast a line, wait for a bite, reel the fish in, fill a basket and
sell the catch for money. The look is the angled, cosy camera of old Indonesian social
fishing games: the ground is squashed on screen, props and characters are drawn back to
front, and the pond sits in the middle of the village green.

The game text is written in natural, casual Indonesian.

## Status

Milestone 1 (`v0.1.0`) is complete:

- Email-free account with unique username and password. Registration requires accepting
  the terms and conditions first. The owner name `Ko_Tetsoe` is reserved on the server.
- One shared pond room on Cloudflare Workers + Durable Objects (Asia-Pacific region).
  Player data is owned by the server and synced over WebSocket.
- Angled 2.5D pond, dock, shoreline, village trees and animated characters drawn on a
  single Canvas view.
- Full fishing loop: walk, cast, wait, bite, reel, land the fish.
- Fishing level and XP, basket capacity that grows with level, fish basket, selling fish
  for money, and a storage (Gudang) for items.
- Lightweight offline fallback: if the server cannot be reached the pond still works
  with a local save and reconnects on its own.
- Landscape only, edge anchored HUD scaled from screen height, notch and cutout safe.
- APK built and published to GitHub Releases by GitHub Actions.

The APK does not ship with a live server address yet. The default address in
`BuildConfig.SERVER_URL` is a placeholder; deploy the Worker (see below), then either
set the address in the app's login screen or rebuild with
`-Pmancing.serverUrl=https://your-worker.workers.dev`.

## Download

Grab the latest APK from the [Releases](../../releases) page: `MancingPerkoro.apk`.
Minimum Android 8.0 (API 28), target SDK 35, package `com.mancingperkoro.game`.
The only permissions are internet access and network state.

## Roadmap

The full feature set is planned across eight milestones. Each milestone ends with a
tagged release and an APK on the Releases page.

### v0.1.0 - First pond (done)

- App skeleton, login and registration with terms, one pond room, walking, fishing,
  XP and level, basket, selling, storage, online presence of other players.

### v0.2.0 - Rods and storage

- Inventory for fish and items, sell fish, money balance, rod shop with rods, bait and
  rod upgrades.

### v0.3.0 - Style and home

- Character creation (name, male or female), clothing, pants, hair and face shops,
  rotate the character preview. Wing items are replaced by a fish strapped to the back.
- House: buy furniture, wallpaper, floors, rotate placement, reject invalid placement,
  visit a friend's house.

### v0.4.0 - Farm

- Buy farm plots, seed shop, water, fertiliser, pesticide, herbicide, vitamins, harvest,
  flowers that can fall off, a big old tree in the field, wood, and thieves who can steal
  the harvest. Real-time growth.

### v0.5.0 - Friends, chat, ranking

- Friend list, add friend, online status, trading and sending items, sending money to
  other players.
- World and pond chat, direct messages with a conversation list and stored history.
- Leaderboards for highest fishing level, most money, best farming. Titles shown on
  profiles and in chat.

### v0.6.0 - Game masters

- `Ko_Tetsoe` account with GM badge and title in chat and profile, kick, mute and ban
  tools with an audit log. All role checks on the server.

### v0.7.0 - Relationships

- Send a dating request; the receiver sees it and accepts or rejects it; the sender gets
  a rejection notice. Give flowers, break up, one partner at a time, relationship status
  on the profile.

### v1.0.0 - Stability

- Performance on low-end phones (Realme 3 class), reconnect handling, screen scaling,
  anti-spam, backups and regression tests.

### Later milestones also include

- Three maps only: the fishing spot, the town centre for shopping, and the farm. The
  fishing spot and the town centre each have areas 1-5: the same map, but each area is
  its own channel with its own players.
- Livestock: chickens (eggs), dairy cows (milk), pigs and dogs. All can be fed and feed
  can run out.
- Profile: main level, fishing level, money, status (healthy, hungry, tired, happy) and
  relationship status.
- Economy rule: money comes only from selling fish and selling farm produce. There is
  no coin purchase, top-up, recharge, daily bonus or cash gift.
- No Chinese chess, Tien Len or any card room.

## How to play

- Drag the left side of the screen to walk. Walk onto the dock or close to the pond edge.
- Tap **Lempar** to cast. The float drops into the pond and starts to bob.
- When the float splashes, tap **TARIK!** before the window closes.
- Then tap **REEL!** quickly until the bar fills. Fill it before it drains and the fish
  is yours.
- Open **Keranjang** to see your catch and **Jual Semua** to turn fish into money.
- Open **Gudang** to see stored items. **Keluar** signs out.

## Project layout

```
app/                     Android app (Kotlin, no web view, no heavy engine)
  src/main/java/com/mancingperkoro/game/
    game/                Fish table, progression rules, fishing state machine
    model/               Player state and wire models
    net/                 HTTPS account API, WebSocket room client, session
    render/              Angled 2.5D world renderer and CC0 art loader
    world/               Pond, dock and walkable area geometry
    ui/                  Login screen, game activity and full-screen game view
  src/main/assets/art/   CC0 artwork (see THIRD_PARTY_ASSETS.md)
  src/test/java/         Unit, layout and screenshot tests (Robolectric)
server/                  Cloudflare Worker + Durable Object pond room
  src/index.js           Worker routing, accounts, tokens, WebSocket room
  src/game.js            Game rules shared with the app and the Node tests
  test/                  Node test suite
.github/workflows/       GitHub Actions release workflow
scripts/deploy-server.sh Helper to deploy the Worker
```

## Server

The server is a single Cloudflare Worker with one Durable Object per pond. It runs in the
Asia-Pacific location hint, close to Indonesia, and stores accounts, hashed passwords,
tokens and all player data (level, XP, money, basket, items, farm, house, appearance,
friends, partner, title, mute and ban fields) in Durable Object storage. The pond
coordinator hands out short position updates over WebSocket; fish rolls and selling are
decided on the server so a modified client cannot mint money.

### Deploy it yourself

You need a free Cloudflare account and a Cloudflare API token with the
"Edit Cloudflare Workers" permission. Never paste tokens into chat, code or commits.

```bash
cd server
npm install
export CLOUDFLARE_API_TOKEN=...        # your own shell only
export CLOUDFLARE_ACCOUNT_ID=...
npx wrangler secret put GM_PASSWORD    # optional, enables the owner account Ko_Tetsoe
npx wrangler deploy
```

`scripts/deploy-server.sh` does the deploy after the two variables are exported.

1. Open `https://<your-worker>.workers.dev/api/health` in a browser. You should see
   `{"ok":true,...}`.
2. In the app, tap the **Server** button on the login screen and paste that address.
   It is saved on the device. Alternatively build with
   `-Pmancing.serverUrl=https://<your-worker>.workers.dev`.
3. Register a normal account and start fishing. Register `Ko_Tetsoe` with the GM code
   you set as `GM_PASSWORD`. Without that secret the name stays locked.

Local server for development:

```bash
cd server
npm install
npx wrangler dev                                # http://127.0.0.1:8787
```

The login screen accepts a plain `http://` address for local testing on an emulator
(for example `http://10.0.2.2:8787`); release builds block cleartext traffic.

## Build and test

Requirements: JDK 17, Android SDK with platform 35 and build tools 35, Gradle 8.9.

```bash
gradle --no-daemon testDebugUnitTest     # unit, layout and screenshot tests
gradle --no-daemon assembleRelease       # app/build/outputs/apk/release/app-release.apk
cd server && npm test                    # server rule tests
```

The screenshot tests render the real game view at 1280x720, 1520x720 with a left
cutout, 1600x720 with a right cutout and 2340x1080, check that every HUD element and
panel stays inside the safe area without overlap, and write PNGs to
`app/build/screenshots`.

## Layout checks

The screenshot tests render the real game view and login screen with Robolectric at
1280x720, 1520x720 (left cutout 84 px), 1600x720 (right cutout 88 px) and 2340x1080
(left cutout 100 px). They check that every HUD element, panel and button stays inside
the safe area and that nothing overlaps. The release workflow uploads the rendered PNGs
as the `layout-screenshots` artifact on each run (see the Actions tab).

Not yet checked on a physical phone. The Realme 3 touch feel, frame rate and data use
still need a hands-on run with the release APK.

## Artwork

All bundled art is free for commercial use, made by people and listed in
[THIRD_PARTY_ASSETS.md](THIRD_PARTY_ASSETS.md). No asset comes from the Avatar TeamMobi
game files. The pond, dock, terrain, characters and HUD are original Canvas drawings.

## License

MIT, see [LICENSE](LICENSE). Third-party artwork keeps its own license.
