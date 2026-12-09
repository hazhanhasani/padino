# Padino Edge API Worker

Worker name: `padino-api`

Purpose: public edge entry point for the Padino mobile API and admin API. The Django backend remains the source of truth for authentication, ad verification, wallet accounting and payouts.

## Current deployed behavior

- `GET /`: returns basic service status.
- `GET /health`: returns Worker health and whether the upstream configuration exists.
- `/api/v1/*`: proxies to the configured HTTPS API origin and signs the request with HMAC-SHA256.
- Until both `API_ORIGIN` and `EDGE_SHARED_SECRET` are configured, API routes return 503 by design.
- CORS is disabled for browser origins until `CORS_ALLOWED_ORIGINS` is configured. Native Android requests without an Origin header can reach the Worker.

## Cloudflare configuration

Set these values in the Worker settings after the Backend origin is deployed:

### Plain-text variables

- `API_ORIGIN`: HTTPS origin only, e.g. `https://api.example.ir`. Do not include a path, query or trailing application route.
- `CORS_ALLOWED_ORIGINS`: comma-separated exact browser origins, e.g. `https://admin.example.ir`. Do not use wildcard origins with credentials.

### Secret

- `EDGE_SHARED_SECRET`: at least 32 random bytes. Configure it as a Worker Secret and configure the same value in the Backend secret manager. Never commit it or put it in the Android app.

## Backend signature verification

The Worker signs this newline-separated canonical message:

```text
METHOD
PATH_AND_QUERY
TIMESTAMP
REQUEST_ID
BODY_SHA256
```

Headers:

- `X-Padino-Edge-Timestamp`
- `X-Padino-Edge-Request-Id`
- `X-Padino-Edge-Body-SHA256`
- `X-Padino-Edge-Signature`

The Backend must independently calculate the request body SHA-256 and HMAC-SHA256, enforce a short timestamp window, compare signatures in constant time, and reject replayed request IDs. Until this verification is implemented on the Backend, do not set the Worker origin/secret for production traffic.

## Public URL

The Worker has been deployed to the account's `workers.dev` subdomain.\n\n- Base URL: https://padino-api.hazhanhasani4268.workers.dev\n- Health check: https://padino-api.hazhanhasani4268.workers.dev/health\n- Worker script: `padino-api`\n- Current state: edge health endpoint is active; API proxy waits for the Backend origin and shared secret.

## Security notes

- The Worker is an edge gateway, not a financial ledger.
- Do not trust client-supplied reward events as proof of payment entitlement.
- Do not store personal, bank or authentication data in Worker logs.
- The current Worker does not implement rate limiting yet. Add Cloudflare Rate Limiting or a dedicated backend policy before public launch.
- No Tapsell credentials, bank credentials or application secrets belong in this repository.
