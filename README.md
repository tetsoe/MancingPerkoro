# Mancing Perkoro

An online 2.5D fishing game for Android, built in native Kotlin. Players share one pond,
walk the wooden dock, cast a line, wait for a bite, reel the fish in, fill a basket and
sell the catch for money. The camera is angled and cosy: the ground is squashed on
screen, props and characters are drawn back to front, and the pond sits in the middle of
the village green.

The game text is written in casual Indonesian.

## Features

- One shared pond room on Cloudflare Workers + Durable Objects (Asia-Pacific region).
  Player data is owned by the server and synced over WebSocket.
- Angled 2.5D pond, dock, shoreline, village trees and animated characters drawn on a
  single Canvas view.
- Full fishing loop: walk, cast, wait, bite, reel, land the fish.
- Nine fish species unlocked by fishing level, XP and level-ups, titles, a fish basket
  that grows with level, selling the whole basket for money, and a Gudang for items.
- Account with username and password only: register and you are in the game at once.
- Pond chat and tappable player profiles.
- Lightweight offline fallback: if the server cannot be reached the pond still works
  with a local save and reconnects on its own.
- Landscape only, edge-anchored HUD scaled from screen height, notch and cutout safe.
- APK built and published to GitHub Releases by GitHub Actions.

## Download

Get the latest APK from the [Releases](../../releases) page: `MancingPerkoro.apk`.
Minimum Android 8.0 (API 28), target SDK 35, package `com.mancingperkoro.game`.
The only permissions are internet access and network state.

## How to play

- Drag the left side of the screen to walk. Walk onto the dock or close to the pond edge.
- Tap **Lempar** to cast. The float drops into the pond and starts to bob.
- When the float splashes, tap **TARIK!** before the window closes.
- Then tap **REEL!** quickly until the bar fills. Fill it before it drains and the fish
  is yours.
- Open **Keranjang** to see your catch and **Jual Semua** to turn fish into money.
- Open **Gudang** to see stored items. **Keluar** signs out.

## Account and server

The app connects to the Mancing Perkoro server at
`https://mancing-perkoro-server.mancingperkoro.workers.dev`. That address is built into
the app, so players do not need to enter anything. On first launch they type a username
and a password, then press **Daftar**. The account is created, signed in and the game
opens. On later launches they press **Login**.

Account rules:

- Username: 3 to 16 characters, only letters, digits and underscore. Each username can
  be used once, regardless of letter case.
- Password: at least 4 characters.
- No email, no verification step and no other fields.

The server is a single Cloudflare Worker with one Durable Object per pond. It stores
accounts, password hashes, tokens and all player data (level, XP, money, basket, items,
rod, farm, house, look, friends, partner and title) in Durable Object storage. Fish
rolls, XP and selling are decided on the server, so a modified client cannot create
fish or money.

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

`scripts/deploy-server.sh` does the deploy after the two variables are exported.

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
(left cutout 100 px). They check that every HUD element, panel and button stays inside
the safe area without overlap, and write PNGs to `app/build/screenshots`. The release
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

## Roadmap

The full feature set is planned across eight milestones. Each milestone ends with a
tagged release and an APK on the Releases page.

### v0.1.0 - First pond (done)

- App skeleton, login and registration, one pond room, walking, fishing, XP and level,
  basket, selling, storage, online presence of other players.

### v0.1.1 - Simple sign in (done)

- Register with username and password only. No other fields, no terms check.
- Server address built into the app.

### v0.1.2 - Pond chat and moderation (done)

- Pond chat, player profiles and moderation tools checked on the server.

### v0.2.0 - Rods and storage

- Inventory for fish and items, sell fish, money balance, rod shop with rods, bait and
  rod upgrades.

### v0.3.0 - Style and home

- Character creation (name, male or female), clothing, pants, hair and face shops,
  rotate the character preview. A fish strapped to the back as a cosmetic item.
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

### v0.6.0 - Relationships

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
- No board games, card games or gambling rooms.

## License

MIT, see [LICENSE](LICENSE). Third-party artwork keeps its own license; see
[THIRD_PARTY_ASSETS.md](THIRD_PARTY_ASSETS.md).
