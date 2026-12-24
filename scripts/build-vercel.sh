#!/usr/bin/env sh
set -eu
# Reject missing/unexpected backend origins; never inject a credential.
case "${VERCEL_API_BASE:-}" in
  https://*) ;;
  *) echo "Set VERCEL_API_BASE to the public HTTPS Render service origin" >&2; exit 1 ;;
esac
mkdir -p dist
cp src/main/resources/static/* dist/
# Node safely serializes the chosen non-secret HTTPS origin.
node -e 'const fs=require("fs");const u=new URL(process.env.VERCEL_API_BASE);if(u.protocol!=="https:"||u.username||u.password||u.pathname!=="/"||u.search||u.hash)throw new Error("Use an HTTPS origin only");fs.writeFileSync("dist/config.js","window.LEDGERPAY_API_BASE = "+JSON.stringify(u.origin)+";\\n")'
