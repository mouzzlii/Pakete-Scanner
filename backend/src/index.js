const SESSION_TTL_MS = 30 * 24 * 60 * 60 * 1000;
const INVITE_TTL_MS = 24 * 60 * 60 * 1000;
const PASSWORD_ITERATIONS = 210000;
const CARRIERS = new Set(["AUSTRIAN_POST", "DPD", "GLS", "HERMES", "UPS", "DHL", "FEDEX", "OTHER"]);
const AUDIT_ACTIONS = new Set([
  "MEMBER_SIGNED_IN", "MEMBER_DEACTIVATED", "PARCEL_SCANNED", "PARCEL_REVIEWED",
  "PARCEL_ACCEPTED", "PARCEL_PICKUP_AUTHORIZED", "PARCEL_HANDED_TO_CUSTOMER",
  "CARRIER_DELIVERY_RECORDED", "CARRIER_COLLECTION_RECORDED",
  "PRINT_JOB_QUEUED", "PRINT_JOB_SUBMITTED", "PRINT_JOB_FAILED",
  "PARTNER_CONNECTION_CHANGED", "SHOP_SETTINGS_CHANGED"
]);

const json = (data, status = 200) => new Response(JSON.stringify(data), {
  status,
  headers: { "content-type": "application/json; charset=utf-8", "cache-control": "no-store" }
});
const fail = (message, status = 400) => json({ error: message }, status);
const id = () => crypto.randomUUID();
const now = () => Date.now();
const encoder = new TextEncoder();

function bytesToHex(bytes) {
  return [...new Uint8Array(bytes)].map(value => value.toString(16).padStart(2, "0")).join("");
}
function bytesToBase64Url(bytes) {
  let binary = "";
  for (const byte of new Uint8Array(bytes)) binary += String.fromCharCode(byte);
  return btoa(binary).replace(/=/g, "").replace(/\+/g, "-").replace(/\//g, "_");
}
function randomToken(byteLength = 32) {
  const bytes = new Uint8Array(byteLength);
  crypto.getRandomValues(bytes);
  return bytesToBase64Url(bytes);
}
async function sha256(value) {
  return bytesToHex(await crypto.subtle.digest("SHA-256", encoder.encode(value)));
}
async function passwordHash(password, saltHex) {
  const key = await crypto.subtle.importKey("raw", encoder.encode(password), "PBKDF2", false, ["deriveBits"]);
  const bits = await crypto.subtle.deriveBits({
    name: "PBKDF2",
    salt: Uint8Array.from(saltHex.match(/.{2}/g) || [], pair => parseInt(pair, 16)),
    iterations: PASSWORD_ITERATIONS,
    hash: "SHA-256"
  }, key, 256);
  return bytesToHex(bits);
}
function constantTimeEqual(a, b) {
  if (typeof a !== "string" || typeof b !== "string" || a.length !== b.length) return false;
  let difference = 0;
  for (let index = 0; index < a.length; index++) difference |= a.charCodeAt(index) ^ b.charCodeAt(index);
  return difference === 0;
}
function validPassword(value) {
  return typeof value === "string" && value.length >= 12 && value.length <= 128 &&
    !/[\u0000-\u001f\u007f]/.test(value);
}
function validUsername(value) {
  return typeof value === "string" && /^[a-zA-Z0-9._-]{3,40}$/.test(value);
}
async function bodyJson(request, maxBytes = 8192) {
  const raw = await request.text();
  if (encoder.encode(raw).length > maxBytes) throw new Error("REQUEST_TOO_LARGE");
  return JSON.parse(raw);
}
function bearer(request) {
  const value = request.headers.get("authorization") || "";
  return value.startsWith("Bearer ") ? value.slice(7).trim() : "";
}
async function sessionFor(request, env) {
  const token = bearer(request);
  if (!token || token.length > 200) return null;
  const tokenHash = await sha256(token);
  const session = await env.DB.prepare(
    "SELECT u.id AS user_id, u.shop_id, u.username, u.role, u.active, s.shop_code, s.display_name " +
    "FROM sessions x JOIN users u ON u.id=x.user_id JOIN shops s ON s.id=u.shop_id " +
    "WHERE x.token_hash=? AND x.revoked_at IS NULL AND x.expires_at>? LIMIT 1"
  ).bind(tokenHash, now()).first();
  return session && session.active === 1 ? session : null;
}
function requireAdmin(session) {
  return session?.role === "ADMINISTRATOR";
}
async function audit(env, session, action, subjectReference = null, outcomeCode = null) {
  if (!AUDIT_ACTIONS.has(action)) return;
  await env.DB.prepare(
    "INSERT INTO audit_events (id,shop_id,actor_user_id,action,subject_reference,occurred_at,outcome_code) VALUES (?,?,?,?,?,?,?)"
  ).bind(id(), session.shop_id, session.user_id, action, subjectReference, now(), outcomeCode).run();
}

async function bootstrap(request, env) {
  if (!env.BOOTSTRAP_TOKEN) return fail("Bootstrap ist serverseitig nicht eingerichtet.", 503);
  const body = await bodyJson(request);
  if (!constantTimeEqual(String(body.bootstrapToken || ""), env.BOOTSTRAP_TOKEN)) return fail("Ungültige Einrichtung.", 403);
  const existing = await env.DB.prepare("SELECT COUNT(*) AS count FROM shops").first();
  if ((existing?.count || 0) > 0) return fail("Einrichtung wurde bereits abgeschlossen.", 409);
  const shopName = String(body.shopName || "").trim();
  const username = String(body.username || "").trim();
  const password = body.password;
  if (!shopName || shopName.length > 120 || !validUsername(username) || !validPassword(password)) {
    return fail("Shopname, Benutzername oder Passwort sind ungültig.");
  }
  const shopId = id();
  const shopCode = randomToken(6).toUpperCase().replace(/[-_]/g, "A").slice(0, 8);
  const userId = id();
  const salt = randomToken(16);
  const saltHex = [...atob(salt.replace(/-/g, "+").replace(/_/g, "/") + "==")].map(c => c.charCodeAt(0).toString(16).padStart(2, "0")).join("");
  const hash = await passwordHash(password, saltHex);
  const timestamp = now();
  await env.DB.batch([
    env.DB.prepare("INSERT INTO shops (id,shop_code,display_name,created_at) VALUES (?,?,?,?)").bind(shopId, shopCode, shopName, timestamp),
    env.DB.prepare("INSERT INTO users (id,shop_id,username,password_salt,password_hash,role,created_at) VALUES (?,?,?,?,?,'ADMINISTRATOR',?)").bind(userId, shopId, username, saltHex, hash, timestamp)
  ]);
  return json({ shopCode, username, message: "Paketshop und Administrator wurden eingerichtet. Den Shop-Code sicher aufbewahren." }, 201);
}

async function login(request, env) {
  const body = await bodyJson(request);
  const shopCode = String(body.shopCode || "").trim().toUpperCase();
  const username = String(body.username || "").trim();
  const password = body.password;
  if (!shopCode || !validUsername(username) || typeof password !== "string" || password.length > 128) {
    return fail("Anmeldedaten ungültig.", 401);
  }
  const ip = request.headers.get("CF-Connecting-IP") || "unknown";
  const attemptKey = await sha256(shopCode + "|" + username.toLowerCase() + "|" + ip);
  const recent = await env.DB.prepare(
    "SELECT COUNT(*) AS count FROM login_attempts WHERE attempt_key=? AND attempted_at>?"
  ).bind(attemptKey, now() - 15 * 60 * 1000).first();
  if ((recent?.count || 0) >= 10) return fail("Zu viele Anmeldeversuche. Bitte später erneut versuchen.", 429);
  await env.DB.prepare("INSERT INTO login_attempts (attempt_key,attempted_at) VALUES (?,?)").bind(attemptKey, now()).run();
  const user = await env.DB.prepare(
    "SELECT u.id,u.shop_id,u.password_salt,u.password_hash,u.role,u.active " +
    "FROM users u JOIN shops s ON s.id=u.shop_id WHERE s.shop_code=? AND u.username=? LIMIT 1"
  ).bind(shopCode, username).first();
  if (!user || user.active !== 1) return fail("Anmeldedaten ungültig.", 401);
  const supplied = await passwordHash(password, user.password_salt);
  if (!constantTimeEqual(supplied, user.password_hash)) return fail("Anmeldedaten ungültig.", 401);
  const token = randomToken(32);
  const timestamp = now();
  await env.DB.prepare("INSERT INTO sessions (token_hash,user_id,created_at,expires_at) VALUES (?,?,?,?)")
    .bind(await sha256(token), user.id, timestamp, timestamp + SESSION_TTL_MS).run();
  await audit(env, { user_id: user.id, shop_id: user.shop_id }, "MEMBER_SIGNED_IN");
  return json({ token, expiresAt: timestamp + SESSION_TTL_MS, user: { id: user.id, shopId: user.shop_id, role: user.role } });
}

async function createInvite(request, env, session) {
  if (!requireAdmin(session)) return fail("Administratorrechte erforderlich.", 403);
  const token = randomToken(24);
  const timestamp = now();
  await env.DB.prepare(
    "INSERT INTO invites (token_hash,shop_id,role,created_by,created_at,expires_at) VALUES (?,?, 'EMPLOYEE',?,?,?)"
  ).bind(await sha256(token), session.shop_id, session.user_id, timestamp, timestamp + INVITE_TTL_MS).run();
  return json({ inviteCode: token, expiresAt: timestamp + INVITE_TTL_MS, role: "EMPLOYEE" }, 201);
}

async function joinShop(request, env) {
  const body = await bodyJson(request);
  const inviteCode = String(body.inviteCode || "");
  const username = String(body.username || "").trim();
  const password = body.password;
  if (inviteCode.length < 20 || inviteCode.length > 100 || !validUsername(username) || !validPassword(password)) {
    return fail("Einladung, Benutzername oder Passwort sind ungültig.");
  }
  const inviteHash = await sha256(inviteCode);
  const timestamp = now();
  const invite = await env.DB.prepare(
    "UPDATE invites SET used_at=? WHERE token_hash=? AND used_at IS NULL AND expires_at>? RETURNING shop_id,role"
  ).bind(timestamp, inviteHash, timestamp).first();
  if (!invite) return fail("Einladung ungültig oder bereits verwendet.", 409);
  const userId = id();
  const salt = randomToken(16);
  const saltHex = [...atob(salt.replace(/-/g, "+").replace(/_/g, "/") + "==")].map(c => c.charCodeAt(0).toString(16).padStart(2, "0")).join("");
  const hash = await passwordHash(password, saltHex);
  try {
    await env.DB.prepare(
      "INSERT INTO users (id,shop_id,username,password_salt,password_hash,role,created_at) VALUES (?,?,?,?,?,?,?)"
    ).bind(userId, invite.shop_id, username, saltHex, hash, invite.role, timestamp).run();
  } catch {
    return fail("Benutzername bereits vergeben. Bitte neue Einladung anfordern.", 409);
  }
  return json({ userId, shopId: invite.shop_id, role: invite.role }, 201);
}

async function shopState(env, session) {
  const [parcels, printJobs, partners, members] = await Promise.all([
    env.DB.prepare("SELECT id,tracking_number,carrier_id,status,created_at,updated_at FROM parcels WHERE shop_id=? ORDER BY updated_at DESC LIMIT 500").bind(session.shop_id).all(),
    env.DB.prepare("SELECT id,created_by,parcel_ids_json,source_device_id,status,created_at,updated_at FROM print_jobs WHERE shop_id=? ORDER BY created_at DESC LIMIT 100").bind(session.shop_id).all(),
    env.DB.prepare("SELECT carrier_id,state,enabled_operations_json,last_verified_at,updated_at FROM partner_connections WHERE shop_id=? ORDER BY carrier_id").bind(session.shop_id).all(),
    env.DB.prepare("SELECT id,username,role,active,created_at FROM users WHERE shop_id=? ORDER BY created_at").bind(session.shop_id).all()
  ]);
  return json({
    shop: { id: session.shop_id, code: session.shop_code, name: session.display_name },
    currentUser: { id: session.user_id, username: session.username, role: session.role },
    parcels: parcels.results || [],
    printJobs: printJobs.results || [],
    partnerConnections: partners.results || [],
    members: requireAdmin(session) ? (members.results || []) : undefined
  });
}

async function addParcel(request, env, session) {
  const body = await bodyJson(request);
  const trackingNumber = String(body.trackingNumber || "").trim().toUpperCase();
  const carrierId = String(body.carrierId || "").trim().toUpperCase();
  const status = String(body.status || "DRAFT").toUpperCase();
  if (!trackingNumber || trackingNumber.length > 120 || /[\u0000-\u001f\u007f]/.test(trackingNumber) ||
      !CARRIERS.has(carrierId) || !["DRAFT","ACCEPTED","AWAITING_CARRIER","RECEIVED","HANDED_TO_CUSTOMER","HANDED_TO_CARRIER"].includes(status)) {
    return fail("Paketdaten ungültig.");
  }
  const parcelId = id();
  const timestamp = now();
  const result = await env.DB.prepare(
    "INSERT INTO parcels (id,shop_id,tracking_number,carrier_id,status,created_by,created_at,updated_at) VALUES (?,?,?,?,?,?,?,?) ON CONFLICT(shop_id,tracking_number) DO NOTHING"
  ).bind(parcelId, session.shop_id, trackingNumber, carrierId, status, session.user_id, timestamp, timestamp).run();
  if ((result.meta?.changes || 0) === 0) {
    const existing = await env.DB.prepare("SELECT id FROM parcels WHERE shop_id=? AND tracking_number=?")
      .bind(session.shop_id, trackingNumber).first();
    return json({ duplicate: true, parcelId: existing?.id }, 200);
  }
  await audit(env, session, "PARCEL_SCANNED", parcelId);
  return json({ id: parcelId, trackingNumber, carrierId, status, createdAt: timestamp }, 201);
}

async function createPrintJob(request, env, session) {
  const body = await bodyJson(request);
  const idempotencyKey = String(body.idempotencyKey || "");
  const sourceDeviceId = String(body.sourceDeviceId || "");
  const localDocumentRef = String(body.localDocumentRef || "");
  const parcelIds = Array.isArray(body.parcelIds) ? [...new Set(body.parcelIds.filter(x => typeof x === "string" && x.length <= 80))] : [];
  if (idempotencyKey.length < 8 || idempotencyKey.length > 120 || !sourceDeviceId ||
      sourceDeviceId.length > 120 || !localDocumentRef || localDocumentRef.length > 120 ||
      parcelIds.length < 1 || parcelIds.length > 20) return fail("Druckauftrag ungültig.");
  const placeholders = parcelIds.map(() => "?").join(",");
  const found = await env.DB.prepare(
    "SELECT COUNT(*) AS count FROM parcels WHERE shop_id=? AND id IN (" + placeholders + ")"
  ).bind(session.shop_id, ...parcelIds).first();
  if ((found?.count || 0) !== parcelIds.length) return fail("Mindestens ein Paket gehört nicht zu diesem Paketshop.", 403);
  const existing = await env.DB.prepare("SELECT id,status FROM print_jobs WHERE shop_id=? AND idempotency_key=?")
    .bind(session.shop_id, idempotencyKey).first();
  if (existing) return json({ id: existing.id, status: existing.status, duplicateRequest: true });
  const jobId = id();
  const timestamp = now();
  await env.DB.prepare(
    "INSERT INTO print_jobs (id,shop_id,created_by,idempotency_key,parcel_ids_json,source_device_id,local_document_ref,status,created_at,updated_at) VALUES (?,?,?,?,?,?,?,'QUEUED',?,?)"
  ).bind(jobId, session.shop_id, session.user_id, idempotencyKey, JSON.stringify(parcelIds), sourceDeviceId, localDocumentRef, timestamp, timestamp).run();
  await audit(env, session, "PRINT_JOB_QUEUED", jobId);
  return json({ id: jobId, status: "QUEUED", sourceDeviceId, createdAt: timestamp }, 201);
}

async function updatePrintJob(request, env, session, jobId) {
  const body = await bodyJson(request);
  const next = String(body.status || "");
  const deviceId = String(body.deviceId || "");
  if (!["SUBMITTED_TO_ANDROID_PRINT","CONFIRMED","FAILED","CANCELLED"].includes(next)) return fail("Druckstatus ungültig.");
  const job = await env.DB.prepare(
    "SELECT id,created_by,source_device_id,status FROM print_jobs WHERE id=? AND shop_id=? LIMIT 1"
  ).bind(jobId, session.shop_id).first();
  if (!job) return fail("Druckauftrag nicht gefunden.", 404);
  if (job.source_device_id !== deviceId || (job.created_by !== session.user_id && !requireAdmin(session))) {
    return fail("Druckauftrag darf nur vom Ursprungsgerät aktualisiert werden.", 403);
  }
  const allowed = (job.status === "QUEUED" && ["SUBMITTED_TO_ANDROID_PRINT","FAILED","CANCELLED"].includes(next)) ||
    (job.status === "SUBMITTED_TO_ANDROID_PRINT" && ["CONFIRMED","FAILED"].includes(next));
  if (!allowed) return fail("Ungültiger Druckstatuswechsel.", 409);
  await env.DB.prepare("UPDATE print_jobs SET status=?,updated_at=? WHERE id=? AND shop_id=?")
    .bind(next, now(), jobId, session.shop_id).run();
  const action = next === "FAILED" ? "PRINT_JOB_FAILED" : "PRINT_JOB_SUBMITTED";
  await audit(env, session, action, jobId);
  return json({ id: jobId, status: next });
}

async function deactivateMember(env, session, userId) {
  if (!requireAdmin(session)) return fail("Administratorrechte erforderlich.", 403);
  if (userId === session.user_id) return fail("Der eigene Administratorzugang kann hier nicht deaktiviert werden.", 409);
  const result = await env.DB.prepare("UPDATE users SET active=0 WHERE id=? AND shop_id=? AND role='EMPLOYEE'")
    .bind(userId, session.shop_id).run();
  if ((result.meta?.changes || 0) !== 1) return fail("Mitarbeiter nicht gefunden.", 404);
  await env.DB.prepare("UPDATE sessions SET revoked_at=? WHERE user_id=? AND revoked_at IS NULL").bind(now(), userId).run();
  await audit(env, session, "MEMBER_DEACTIVATED", userId);
  return json({ deactivated: true });
}

export default {
  async fetch(request, env) {
    const url = new URL(request.url);
    const path = url.pathname.replace(/\/$/, "") || "/";
    if (request.method === "GET" && path === "/health") return json({ ok: true, service: "trakuna-shop-api" });
    try {
      if (request.method === "POST" && path === "/v1/bootstrap") return await bootstrap(request, env);
      if (request.method === "POST" && path === "/v1/login") return await login(request, env);
      if (request.method === "POST" && path === "/v1/join") return await joinShop(request, env);
      const session = await sessionFor(request, env);
      if (!session) return fail("Anmeldung erforderlich oder Sitzung abgelaufen.", 401);
      if (request.method === "GET" && path === "/v1/me") {
        return json({ user: { id: session.user_id, username: session.username, role: session.role }, shop: { id: session.shop_id, code: session.shop_code, name: session.display_name } });
      }
      if (request.method === "POST" && path === "/v1/logout") {
        await env.DB.prepare("UPDATE sessions SET revoked_at=? WHERE token_hash=? AND revoked_at IS NULL")
          .bind(now(), await sha256(bearer(request))).run();
        return json({ loggedOut: true });
      }
      if (request.method === "POST" && path === "/v1/invites") return await createInvite(request, env, session);
      if (request.method === "GET" && path === "/v1/shop/state") return await shopState(env, session);
      if (request.method === "POST" && path === "/v1/parcels") return await addParcel(request, env, session);
      if (request.method === "POST" && path === "/v1/print-jobs") return await createPrintJob(request, env, session);
      const printMatch = path.match(/^\/v1\/print-jobs\/([0-9a-f-]{36})$/i);
      if (request.method === "PATCH" && printMatch) return await updatePrintJob(request, env, session, printMatch[1]);
      const memberMatch = path.match(/^\/v1\/members\/([0-9a-f-]{36})\/deactivate$/i);
      if (request.method === "POST" && memberMatch) return await deactivateMember(env, session, memberMatch[1]);
      return fail("Route nicht gefunden.", 404);
    } catch (error) {
      if (error?.message === "REQUEST_TOO_LARGE") return fail("Anfrage zu groß.", 413);
      if (error instanceof SyntaxError) return fail("Ungültiges JSON.");
      return fail("Interner Fehler. Es wurden keine Paket- oder Zugangsdaten protokolliert.", 500);
    }
  }
};
