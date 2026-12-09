# Padino Edge API Worker

Worker name: padino-api

Public base URL: https://padino-api.hazhanhasani4268.workers.dev

Health endpoint: https://padino-api.hazhanhasani4268.workers.dev/health

The Django Backend is the source of truth for users, ad verification, missions, wallet accounting and withdrawals.

## Current behavior

- GET / and GET /health provide Worker health.
- /api/v1/* is proxied to an HTTPS Backend origin only after API_ORIGIN and EDGE_SHARED_SECRET are configured.
- The Worker signs upstream requests with HMAC-SHA256.
- Do not configure production origin/secret until Backend-side signature validation, timestamp checks and replay protection are implemented.
- CORS is exact-origin allowlist only.
- Client SDK callbacks are not treated as proof of payable reward.

## Required configuration

Plain variables:
- API_ORIGIN: HTTPS origin only, no path/query.
- CORS_ALLOWED_ORIGINS: exact browser origins, comma-separated.

Secret:
- EDGE_SHARED_SECRET: at least 32 random bytes; set the same value in Cloudflare Worker Secret and Backend secret manager. Never commit it or put it in Android.

The deployed Worker currently exposes health only; API proxy is intentionally disabled until the Backend is deployed and verifies the HMAC contract.
