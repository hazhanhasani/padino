const API_PREFIX = "/api/v1";
const MAX_BODY_BYTES = 1024 * 1024;
const ALLOWED_METHODS = "GET,POST,PUT,PATCH,DELETE,OPTIONS,HEAD";
const ALLOWED_HEADERS = "Authorization,Content-Type,Idempotency-Key,X-Request-Id";

function json(data, status = 200, headers = {}) {
  const outputHeaders = new Headers(headers);
  outputHeaders.set("Content-Type", "application/json; charset=utf-8");
  outputHeaders.set("Cache-Control", "no-store");
  return new Response(JSON.stringify(data), { status, headers: outputHeaders });
}

function requestId() {
  return crypto.randomUUID();
}

function corsDecision(request, env) {
  const origin = request.headers.get("Origin");
  if (!origin) return { allowed: true, origin: null };

  const allowedOrigins = String(env.CORS_ALLOWED_ORIGINS || "")
    .split(",")
    .map((value) => value.trim())
    .filter(Boolean);

  return {
    allowed: allowedOrigins.includes(origin),
    origin: allowedOrigins.includes(origin) ? origin : null,
  };
}

function addResponseHeaders(response, id, origin) {
  const headers = new Headers(response.headers);
  headers.set("X-Request-Id", id);
  headers.set("X-Content-Type-Options", "nosniff");
  headers.set("Referrer-Policy", "no-referrer");
  headers.set("Cache-Control", "no-store");

  if (origin) {
    headers.set("Access-Control-Allow-Origin", origin);
    headers.set("Access-Control-Allow-Methods", ALLOWED_METHODS);
    headers.set("Access-Control-Allow-Headers", ALLOWED_HEADERS);
    headers.append("Vary", "Origin");
  }

  return new Response(response.body, {
    status: response.status,
    statusText: response.statusText,
    headers,
  });
}

function bytesToHex(bytes) {
  return Array.from(new Uint8Array(bytes), (byte) =>
    byte.toString(16).padStart(2, "0")
  ).join("");
}

function bytesToBase64Url(bytes) {
  let binary = "";
  for (const byte of new Uint8Array(bytes)) binary += String.fromCharCode(byte);
  return btoa(binary).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/g, "");
}

async function hmacSignature(secret, canonical) {
  const key = await crypto.subtle.importKey(
    "raw",
    new TextEncoder().encode(secret),
    { name: "HMAC", hash: "SHA-256" },
    false,
    ["sign"]
  );
  const signature = await crypto.subtle.sign(
    "HMAC",
    key,
    new TextEncoder().encode(canonical)
  );
  return bytesToBase64Url(signature);
}

async function proxyApi(request, env, id, corsOrigin) {
  if (!env.API_ORIGIN || !env.EDGE_SHARED_SECRET) {
    return addResponseHeaders(
      json({
        error: {
          code: "api_origin_not_configured",
          message: "The Padino API origin is not configured yet.",
          request_id: id,
        },
      }, 503),
      id,
      corsOrigin
    );
  }

  if (String(env.EDGE_SHARED_SECRET).length < 32) {
    return addResponseHeaders(
      json({
        error: {
          code: "edge_secret_invalid",
          message: "The edge authentication secret is not configured safely.",
          request_id: id,
        },
      }, 503),
      id,
      corsOrigin
    );
  }

  const sourceUrl = new URL(request.url);
  let origin;
  try {
    origin = new URL(env.API_ORIGIN);
  } catch {
    return addResponseHeaders(json({ error: { code: "api_origin_invalid", request_id: id } }, 503), id, corsOrigin);
  }

  if (origin.protocol !== "https:" || origin.pathname !== "/" || origin.search || origin.hash) {
    return addResponseHeaders(json({ error: { code: "api_origin_invalid", request_id: id } }, 503), id, corsOrigin);
  }

  const method = request.method.toUpperCase();
  let bodyHash = bytesToHex(await crypto.subtle.digest("SHA-256", new Uint8Array()));

  if (method !== "GET" && method !== "HEAD" && request.body) {
    const declaredLength = Number(request.headers.get("Content-Length") || "0");
    if (declaredLength > MAX_BODY_BYTES) {
      return addResponseHeaders(json({ error: { code: "payload_too_large", request_id: id } }, 413), id, corsOrigin);
    }

    const bodyBytes = await request.clone().arrayBuffer();
    if (bodyBytes.byteLength > MAX_BODY_BYTES) {
      return addResponseHeaders(json({ error: { code: "payload_too_large", request_id: id } }, 413), id, corsOrigin);
    }

    bodyHash = bytesToHex(await crypto.subtle.digest("SHA-256", bodyBytes));
  }

  const pathAndQuery = sourceUrl.pathname + sourceUrl.search;
  const timestamp = String(Math.floor(Date.now() / 1000));
  const canonical = [method, pathAndQuery, timestamp, id, bodyHash].join("\n");
  const signature = await hmacSignature(env.EDGE_SHARED_SECRET, canonical);

  const upstreamUrl = new URL(pathAndQuery, origin);
  const headers = new Headers(request.headers);

  // Never trust edge-auth headers supplied by the mobile client.
  headers.delete("X-Padino-Edge-Timestamp");
  headers.delete("X-Padino-Edge-Request-Id");
  headers.delete("X-Padino-Edge-Body-SHA256");
  headers.delete("X-Padino-Edge-Signature");
  headers.set("X-Padino-Edge-Timestamp", timestamp);
  headers.set("X-Padino-Edge-Request-Id", id);
  headers.set("X-Padino-Edge-Body-SHA256", bodyHash);
  headers.set("X-Padino-Edge-Signature", signature);

  const upstreamRequest = new Request(upstreamUrl.toString(), {
    method,
    headers,
    body: method === "GET" || method === "HEAD" ? undefined : request.body,
    redirect: "manual",
  });

  try {
    const upstreamResponse = await fetch(upstreamRequest);
    const safeHeaders = new Headers(upstreamResponse.headers);
    safeHeaders.delete("Server");
    return addResponseHeaders(
      new Response(upstreamResponse.body, {
        status: upstreamResponse.status,
        statusText: upstreamResponse.statusText,
        headers: safeHeaders,
      }),
      id,
      corsOrigin
    );
  } catch {
    console.error(JSON.stringify({ event: "padino_upstream_error", request_id: id }));
    return addResponseHeaders(
      json({ error: { code: "upstream_unavailable", request_id: id } }, 502),
      id,
      corsOrigin
    );
  }
}

export default {
  async fetch(request, env) {
    const id = requestId();
    const cors = corsDecision(request, env);

    if (!cors.allowed) {
      return addResponseHeaders(
        json({ error: { code: "origin_not_allowed", request_id: id } }, 403),
        id,
        null
      );
    }

    if (request.method === "OPTIONS") {
      const headers = new Headers({
        "Access-Control-Allow-Methods": ALLOWED_METHODS,
        "Access-Control-Allow-Headers": ALLOWED_HEADERS,
        "Access-Control-Max-Age": "600",
        "Cache-Control": "no-store",
      });
      if (cors.origin) {
        headers.set("Access-Control-Allow-Origin", cors.origin);
        headers.append("Vary", "Origin");
      }
      headers.set("X-Request-Id", id);
      return new Response(null, { status: 204, headers });
    }

    const url = new URL(request.url);

    if (url.pathname === "/" && request.method === "GET") {
      return addResponseHeaders(
        json({ service: "padino-api", status: "edge-online", version: "0.1.0" }),
        id,
        cors.origin
      );
    }

    if (url.pathname === "/health" && request.method === "GET") {
      return addResponseHeaders(
        json({
          service: "padino-api",
          status: "ok",
          version: "0.1.0",
          api_origin_configured: Boolean(env.API_ORIGIN),
          edge_auth_configured: Boolean(env.EDGE_SHARED_SECRET),
        }),
        id,
        cors.origin
      );
    }

    if (url.pathname === API_PREFIX || url.pathname.startsWith(API_PREFIX + "/")) {
      return proxyApi(request, env, id, cors.origin);
    }

    return addResponseHeaders(
      json({ error: { code: "not_found", request_id: id } }, 404),
      id,
      cors.origin
    );
  },
};
