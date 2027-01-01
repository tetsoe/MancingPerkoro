# Mancing Perkoro server

Cloudflare Worker and Durable Object backend for the Mancing Perkoro Android game.

- One Durable Object (`PondRoom`) is one pond channel. The Worker sends every player
  to room `kolam-1` with the `apac` location hint, so the room stays close to Indonesia.
- Accounts are created on the server. Passwords are stored as PBKDF2-SHA256 hashes with
  a per-account salt. Session tokens are random and expire after 30 days.
- The player object holds every field the roadmap needs: level, XP, money, basket,
  items, rod, farm, house, look, friends, partner, title, mute and ban.
- Catch rolls, XP and selling run on the server. A client cannot invent fish or money.
- `Ko_Tetsoe` can be registered only with the `GM_PASSWORD` secret. Without the secret
  the name is locked.

## Endpoints

| Method | Path | Description |
| --- | --- | --- |
| GET | `/api/health` | Health check with the region and fish count |
| POST | `/api/register` | `{username, password, acceptTerms, gmCode?}` creates an account |
| POST | `/api/login` | `{username, password}` returns a token and the player |
| GET | `/ws?token=...` | WebSocket upgrade to the pond room |

WebSocket messages from the client: `move`, `cast`, `catch`, `sell`, `sync`.
Messages from the server: `welcome`, `players`, `caught`, `catch_failed`, `sold`, `sys`,
`auth`.

## Deploy

```bash
cd server
npm install
export CLOUDFLARE_API_TOKEN=...
export CLOUDFLARE_ACCOUNT_ID=...
npx wrangler secret put GM_PASSWORD
npx wrangler deploy
curl https://<your-worker>.workers.dev/api/health
```

Never commit tokens. Put them in your own shell or CI secrets only.

## Local development

```bash
npm install
npm test                 # rule tests, no network needed
npx wrangler dev         # local server on http://127.0.0.1:8787
```
