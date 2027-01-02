// Dependencies are the runtime's Web APIs only. All privileged calls stay server-side.
export type Config = {
  baseUrl: string;
  adminKey: string;
  publicKeys: readonly string[];
};
type Transport = typeof fetch;
type JsonObject = Record<string, unknown>;
const EMAIL_SUFFIX = "@vip-finance.invalid";
const UUID_V4 = /^[a-f0-9]{8}-[a-f0-9]{4}-4[a-f0-9]{3}-[89ab][a-f0-9]{3}-[a-f0-9]{12}$/i;
const MAX_BODY_BYTES = 4096;
const encoder = new TextEncoder();

function answer(status: number, body: JsonObject): Response {
  return new Response(JSON.stringify(body), {
    status,
    headers: {
      "Content-Type": "application/json; charset=utf-8",
      "Cache-Control": "no-store",
      "X-Content-Type-Options": "nosniff",
      ...(status === 429 ? { "Retry-After": "3600" } : {}),
      ...(status === 405 ? { "Allow": "POST" } : {}),
    },
  });
}

function obj(v: unknown): v is JsonObject {
  return v !== null && typeof v === "object" && !Array.isArray(v);
}

async function boundedBody(req: Request): Promise<JsonObject | null> {
  const size = req.headers.get("content-length");
  if (size !== null && (!/^\d+$/.test(size) || Number(size) > MAX_BODY_BYTES)) return null;
  if (!req.body) return null;
  const reader = req.body.getReader();
  const chunks: Uint8Array[] = [];
  let length = 0;
  try {
    while (true) {
      const part = await reader.read();
      if (part.done) break;
      length += part.value.length;
      if (length > MAX_BODY_BYTES) {
        try { await reader.cancel(); } catch { /* no disclosure */ }
        return null;
      }
      chunks.push(part.value);
    }
    const bytes = new Uint8Array(length);
    let offset = 0;
    for (const chunk of chunks) { bytes.set(chunk, offset); offset += chunk.length; }
    const parsed: unknown = JSON.parse(new TextDecoder("utf-8", { fatal: true }).decode(bytes));
    return obj(parsed) ? parsed : null;
  } catch {
    return null;
  } finally { reader.releaseLock(); }
}

function passwordOk(password: unknown): password is string {
  return typeof password === "string" &&
    Array.from(password).length >= 12 &&
    encoder.encode(password).length <= 72 &&
    !/[\u0000-\u001f\u007f]/u.test(password) &&
    password.trim().length > 0;
}

async function hmac(secret: string, value: string): Promise<string> {
  const key = await crypto.subtle.importKey("raw", encoder.encode(secret), { name: "HMAC", hash: "SHA-256" }, false, ["sign"]);
  const bytes = new Uint8Array(await crypto.subtle.sign("HMAC", key, encoder.encode(value)));
  return Array.from(bytes, (b) => b.toString(16).padStart(2, "0")).join("");
}

function clientBucket(req: Request): string {
  // Managed proxy may append the last hop. Treat it as a soft limiter only.
  // The SQL limiter's global quota is independent of every forwarded header.
  const forwarded = req.headers.get("x-forwarded-for")?.split(",").at(-1)?.trim();
  const real = req.headers.get("x-real-ip")?.trim();
  const candidate = forwarded ?? real ?? "";
  return candidate.length > 0 && candidate.length <= 64 && /^[0-9a-f:.]+$/i.test(candidate)
    ? candidate.toLowerCase() : "shared";
}

function serviceHeaders(key: string): Record<string, string> {
  // The legacy service_role JWT is supported; modern secret keys use apikey.
  return {
    "apikey": key,
    "Content-Type": "application/json",
    ...(/^ey[^.]*\.[^.]+\.[^.]+$/.test(key) ? { Authorization: "Bearer " + key } : {}),
  };
}

async function call(
  transport: Transport, cfg: Config, route: string, key: string, payload: unknown,
  jwt?: string,
): Promise<Response> {
  return transport(new URL(route, cfg.baseUrl), {
    method: "POST",
    headers: { ...serviceHeaders(key), ...(jwt ? { Authorization: "Bearer " + jwt } : {}) },
    body: JSON.stringify(payload),
    redirect: "error",
    signal: AbortSignal.timeout(15000),
  });
}

export async function register(req: Request, cfg: Config, transport: Transport = fetch): Promise<Response> {
  try {
    if (req.method !== "POST") return answer(405, { error: "invalid_request" });
    if (!cfg.adminKey || !cfg.baseUrl || cfg.publicKeys.length === 0) {
      return answer(503, { error: "registration_unavailable" });
    }
    const clientKey = req.headers.get("apikey");
    // This is a publishable client identifier, not a secret or proof of the user's identity.
    if (!clientKey || !cfg.publicKeys.includes(clientKey)) {
      return answer(401, { error: "invalid_request" });
    }
    if (!/^application\/json(?:\s*;|$)/i.test(req.headers.get("content-type") ?? "")) {
      return answer(400, { error: "invalid_request" });
    }
    const body = await boundedBody(req);
    if (!body || Object.keys(body).some(k => k !== "registrationToken" && k !== "password") ||
        typeof body.registrationToken !== "string" ||
        !UUID_V4.test(body.registrationToken) || !passwordOk(body.password)) {
      return answer(400, { error: "invalid_request" });
    }
    const secret = cfg.adminKey;
    // Privacy-preserving, bounded rate limit before any expensive Auth action.
    const clientHash = await hmac(secret, "vip-register-ip-v1:" + clientBucket(req));
    const limit = await call(transport, cfg, "/rest/v1/rpc/vip_identity_registration_limit", secret, { p_client_hash: clientHash });
    if (!limit.ok) return answer(503, { error: "registration_unavailable" });
    const allowed = await limit.json();
    if (allowed === false) return answer(429, { error: "rate_limited" });
    if (allowed !== true) return answer(503, { error: "registration_unavailable" });

    // A UUID retry token plus keyed HMAC yields an opaque 128-bit account ID.
    // Retry with the same UUID and password after a lost response. The token is
    // not the account credential and is not stored. A successful account ID
    // remains valid even when service keys are later rotated.
    const accountId = (await hmac(secret, "vip-account-v1:" + body.registrationToken.toLowerCase())).slice(0, 32);
    const email = accountId + EMAIL_SUFFIX;
    const created = await call(transport, cfg, "/auth/v1/admin/users", secret, {
      email,
      password: body.password,
      email_confirm: true,
      app_metadata: { vip_account_id: accountId, vip_identity_version: 1 },
    });
    if (created.ok) return answer(201, { accountId });

    // A duplicate may be a request retry, but only the original password can
    // prove ownership. Never report whether an account exists on failed proof.
    if (created.status !== 400 && created.status !== 422 && created.status !== 409) {
      return answer(503, { error: "registration_unavailable" });
    }
    const createdError: unknown = await created.json().catch(() => null);
    const duplicateCode = obj(createdError) ? createdError.error_code ?? createdError.code : "";
    if (!["email_exists", "user_already_exists", "identity_already_exists"].includes(String(duplicateCode))) {
      return answer(503, { error: "registration_unavailable" });
    }
    const proof = await call(transport, cfg, "/auth/v1/token?grant_type=password", clientKey, {
      email, password: body.password,
    });
    if (!proof.ok) return answer(503, { error: "registration_unavailable" });
    const session: unknown = await proof.json();
    if (!obj(session) || typeof session.access_token !== "string") {
      return answer(503, { error: "registration_unavailable" });
    }
    const user = obj(session.user) ? session.user : {};
    const metadata = obj(user.app_metadata) ? user.app_metadata : {};
    // Revoke the temporary proof session; never expose tokens or upstream data.
    try {
      await call(transport, cfg, "/auth/v1/logout?scope=local", clientKey, {}, session.access_token);
    } catch { /* proof tokens are not returned or logged, and expire normally */ }
    if (user.email !== email || metadata.vip_account_id !== accountId) {
      return answer(503, { error: "registration_unavailable" });
    }
    return answer(201, { accountId });
  } catch {
    // Includes malformed upstream JSON, unavailable crypto/network, and timeout.
    // No password, secret, token, or provider error is written to logs or responses.
    return answer(503, { error: "registration_unavailable" });
  }
}
