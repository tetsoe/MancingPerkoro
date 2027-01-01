#!/usr/bin/env bash
# Deploy the Mancing Perkoro server to Cloudflare Workers.
# Requires a Cloudflare API token with "Edit Cloudflare Workers" permission and the account id.
# Export them in your own shell (never commit them):
#   export CLOUDFLARE_API_TOKEN=...
#   export CLOUDFLARE_ACCOUNT_ID=...
set -euo pipefail

cd "$(dirname "$0")/../server"

if [ -z "${CLOUDFLARE_API_TOKEN:-}" ] || [ -z "${CLOUDFLARE_ACCOUNT_ID:-}" ]; then
  echo "CLOUDFLARE_API_TOKEN and CLOUDFLARE_ACCOUNT_ID must be set in the environment." >&2
  exit 1
fi

npm install
npx wrangler deploy

echo
echo "Deployed. Open the URL printed above in a browser with /api/health to verify."
echo "Then in the app, tap the Server button on the login screen and paste that URL."
