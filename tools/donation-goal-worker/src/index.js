const JSON_HEADERS = { "content-type": "application/json; charset=utf-8" };
const KOFI_COUNTED_TYPES = new Set(["Donation", "Subscription"]);
const KOFI_SAMPLE_TRANSACTION = "00000000-1111-2222-3333-444444444444";
const MAX_AMOUNT_USD = 100000;

export default {
  async fetch(request, env) {
    const { pathname } = new URL(request.url);
    if (request.method === "GET" && pathname === "/v1/goal") return goal(env);
    if (request.method === "POST" && pathname === "/webhooks/kofi") return kofi(request, env);
    if (request.method === "POST" && pathname === "/webhooks/bmc") return bmc(request, env);
    return new Response("Not found", { status: 404 });
  },
};

async function goal(env) {
  const day = utcDay(Date.now());
  const row = await env.DB.prepare(
    "SELECT COALESCE(SUM(amount_usd), 0) AS raised, COUNT(*) AS supporters FROM donations WHERE day = ?1 AND refunded = 0",
  )
    .bind(day)
    .first();
  const body = {
    schemaVersion: 1,
    date: day,
    goal: Number(env.GOAL_USD),
    raised: Math.round(Number(row?.raised ?? 0) * 100) / 100,
    supporters: Number(row?.supporters ?? 0),
    currency: "USD",
  };
  return new Response(JSON.stringify(body), {
    headers: { ...JSON_HEADERS, "cache-control": "public, max-age=60" },
  });
}

async function readKofiPayload(request) {
  try {
    const contentType = request.headers.get("content-type") ?? "";
    const isForm = contentType.includes("application/x-www-form-urlencoded") || contentType.includes("multipart/form-data");
    const payload = isForm ? JSON.parse(String((await request.formData()).get("data") ?? "")) : await request.json();
    return payload && typeof payload === "object" ? payload : null;
  } catch {
    return null;
  }
}

async function kofi(request, env) {
  const payload = await readKofiPayload(request);
  if (!payload) return reply(400, "malformed");
  if (!env.KOFI_VERIFICATION_TOKEN || !safeEqual(String(payload.verification_token ?? ""), env.KOFI_VERIFICATION_TOKEN)) {
    return reply(401, "unauthorized");
  }
  const transaction = String(payload.kofi_transaction_id ?? "");
  if (!transaction) return reply(400, "missing transaction");
  if (!KOFI_COUNTED_TYPES.has(payload.type) || transaction === KOFI_SAMPLE_TRANSACTION) return reply(200, "ignored");
  const usd = toUsd(Number.parseFloat(payload.amount), payload.currency, env);
  if (usd === null) return reply(200, "ignored");
  const day = utcDay(Date.parse(payload.timestamp) || Date.now());
  await record(env, `kofi:${transaction}`, "kofi", day, usd);
  return reply(200, "recorded");
}

async function bmc(request, env) {
  const raw = await request.text();
  const signature = (request.headers.get("x-signature-sha256") ?? "").trim().toLowerCase();
  if (!env.BMC_SIGNING_SECRET || !(await validSignature(raw, signature, env.BMC_SIGNING_SECRET))) {
    return reply(401, "unauthorized");
  }
  let event;
  try {
    event = JSON.parse(raw);
  } catch {
    return reply(400, "malformed");
  }
  if (event?.live_mode !== true) return reply(200, "ignored");
  const data = event.data ?? {};
  if (data.id === undefined || data.id === null) return reply(200, "ignored");
  const id = `bmc:${data.id}`;
  if (event.type === "donation.refunded") {
    await env.DB.prepare(
      "INSERT INTO donations (id, source, day, amount_usd, refunded) VALUES (?1, 'bmc', ?2, 0, 1) ON CONFLICT(id) DO UPDATE SET refunded = 1",
    )
      .bind(id, utcDay(Date.now()))
      .run();
    return reply(200, "refunded");
  }
  if (event.type !== "donation.created" || data.status !== "succeeded") return reply(200, "ignored");
  const usd = toUsd(Number(data.amount), data.currency, env);
  if (usd === null) return reply(200, "ignored");
  const createdSeconds = Number(data.created_at) || Number(event.created);
  const day = utcDay(Number.isFinite(createdSeconds) && createdSeconds > 0 ? createdSeconds * 1000 : Date.now());
  await record(env, id, "bmc", day, usd);
  return reply(200, "recorded");
}

async function record(env, id, source, day, usd) {
  await env.DB.prepare("INSERT OR IGNORE INTO donations (id, source, day, amount_usd) VALUES (?1, ?2, ?3, ?4)")
    .bind(id, source, day, usd)
    .run();
}

function toUsd(amount, currency, env) {
  if (!Number.isFinite(amount) || amount <= 0) return null;
  let rates;
  try {
    rates = JSON.parse(env.USD_RATES ?? '{"USD":1}');
  } catch {
    return null;
  }
  const rate = Number(rates[String(currency ?? "").toUpperCase()]);
  if (!Number.isFinite(rate) || rate <= 0) return null;
  const usd = Math.round(amount * rate * 100) / 100;
  return usd > 0 && usd <= MAX_AMOUNT_USD ? usd : null;
}

async function validSignature(raw, signature, secret) {
  if (!/^[0-9a-f]{64}$/.test(signature)) return false;
  const encoder = new TextEncoder();
  const key = await crypto.subtle.importKey("raw", encoder.encode(secret), { name: "HMAC", hash: "SHA-256" }, false, ["sign"]);
  const digest = new Uint8Array(await crypto.subtle.sign("HMAC", key, encoder.encode(raw)));
  const expected = Array.from(digest, (byte) => byte.toString(16).padStart(2, "0")).join("");
  return safeEqual(signature, expected);
}

function safeEqual(left, right) {
  const encoder = new TextEncoder();
  const a = encoder.encode(left);
  const b = encoder.encode(right);
  let diff = a.length ^ b.length;
  for (let index = 0; index < Math.max(a.length, b.length); index += 1) {
    diff |= (a[index] ?? 0) ^ (b[index] ?? 0);
  }
  return diff === 0;
}

function utcDay(epochMs) {
  return new Date(epochMs).toISOString().slice(0, 10);
}

function reply(status, message) {
  return new Response(JSON.stringify({ status: message }), { status, headers: JSON_HEADERS });
}
