import assert from "node:assert/strict";
import { readFileSync } from "node:fs";
import { DatabaseSync } from "node:sqlite";
import { test } from "node:test";
import worker from "../src/index.js";

const KOFI_TOKEN = "kofi-test-token";
const BMC_SECRET = "bmc-test-secret";

function environment() {
  const database = new DatabaseSync(":memory:");
  database.exec(readFileSync(new URL("../schema.sql", import.meta.url), "utf8"));
  const DB = {
    prepare(sql) {
      const statement = database.prepare(sql);
      let args = [];
      const bound = {
        bind(...values) {
          args = values;
          return bound;
        },
        async first() {
          return statement.get(...args) ?? null;
        },
        async run() {
          return statement.run(...args);
        },
      };
      return bound;
    },
  };
  return {
    DB,
    GOAL_USD: "50",
    USD_RATES: '{"USD":1,"EUR":1.2}',
    KOFI_VERIFICATION_TOKEN: KOFI_TOKEN,
    BMC_SIGNING_SECRET: BMC_SECRET,
  };
}

async function readGoal(env) {
  const response = await worker.fetch(new Request("https://worker.test/v1/goal"), env);
  assert.equal(response.status, 200);
  return response.json();
}

function kofiForm(fields) {
  const payload = {
    verification_token: KOFI_TOKEN,
    message_id: crypto.randomUUID(),
    timestamp: new Date().toISOString(),
    type: "Donation",
    amount: "5.00",
    currency: "USD",
    kofi_transaction_id: crypto.randomUUID(),
    ...fields,
  };
  return new Request("https://worker.test/webhooks/kofi", {
    method: "POST",
    headers: { "content-type": "application/x-www-form-urlencoded" },
    body: new URLSearchParams({ data: JSON.stringify(payload) }),
  });
}

async function bmcRequest(event, secret = BMC_SECRET) {
  const raw = JSON.stringify(event);
  const key = await crypto.subtle.importKey("raw", new TextEncoder().encode(secret), { name: "HMAC", hash: "SHA-256" }, false, ["sign"]);
  const digest = new Uint8Array(await crypto.subtle.sign("HMAC", key, new TextEncoder().encode(raw)));
  const signature = Array.from(digest, (byte) => byte.toString(16).padStart(2, "0")).join("");
  return new Request("https://worker.test/webhooks/bmc", {
    method: "POST",
    headers: { "content-type": "application/json", "x-signature-sha256": signature },
    body: raw,
  });
}

function bmcEvent(type, data) {
  return {
    event_id: 1,
    type,
    live_mode: true,
    created: Math.floor(Date.now() / 1000),
    attempt: 1,
    data: { id: 98765, status: "succeeded", amount: 15, currency: "USD", created_at: Math.floor(Date.now() / 1000), ...data },
  };
}

test("goal starts empty for today", async () => {
  const goal = await readGoal(environment());
  assert.deepEqual(goal, {
    schemaVersion: 1,
    date: new Date().toISOString().slice(0, 10),
    goal: 50,
    raised: 0,
    supporters: 0,
    currency: "USD",
  });
});

test("ko-fi donation is counted once even when retried", async () => {
  const env = environment();
  const transaction = crypto.randomUUID();
  assert.equal((await worker.fetch(kofiForm({ kofi_transaction_id: transaction }), env)).status, 200);
  assert.equal((await worker.fetch(kofiForm({ kofi_transaction_id: transaction }), env)).status, 200);
  const goal = await readGoal(env);
  assert.equal(goal.raised, 5);
  assert.equal(goal.supporters, 1);
});

test("ko-fi accepts a raw JSON body and converts euros with the fixed rate", async () => {
  const env = environment();
  const request = new Request("https://worker.test/webhooks/kofi", {
    method: "POST",
    headers: { "content-type": "application/json" },
    body: JSON.stringify({
      verification_token: KOFI_TOKEN,
      timestamp: new Date().toISOString(),
      type: "Subscription",
      amount: "10.00",
      currency: "EUR",
      kofi_transaction_id: crypto.randomUUID(),
    }),
  });
  assert.equal((await worker.fetch(request, env)).status, 200);
  assert.equal((await readGoal(env)).raised, 12);
});

test("ko-fi rejects a wrong verification token", async () => {
  const env = environment();
  const response = await worker.fetch(kofiForm({ verification_token: "wrong" }), env);
  assert.equal(response.status, 401);
  assert.equal((await readGoal(env)).raised, 0);
});

test("ko-fi ignores shop orders, the sample transaction, unknown currencies and other days", async () => {
  const env = environment();
  await worker.fetch(kofiForm({ type: "Shop Order" }), env);
  await worker.fetch(kofiForm({ kofi_transaction_id: "00000000-1111-2222-3333-444444444444" }), env);
  await worker.fetch(kofiForm({ currency: "JPY" }), env);
  await worker.fetch(kofiForm({ timestamp: "2020-01-01T10:00:00Z" }), env);
  assert.equal((await readGoal(env)).raised, 0);
});

test("ko-fi malformed body is rejected", async () => {
  const request = new Request("https://worker.test/webhooks/kofi", {
    method: "POST",
    headers: { "content-type": "application/x-www-form-urlencoded" },
    body: new URLSearchParams({ data: "{not json" }),
  });
  assert.equal((await worker.fetch(request, environment())).status, 400);
});

test("buy me a coffee donation is counted and a refund removes it", async () => {
  const env = environment();
  assert.equal((await worker.fetch(await bmcRequest(bmcEvent("donation.created", {})), env)).status, 200);
  assert.equal((await readGoal(env)).raised, 15);
  assert.equal((await worker.fetch(await bmcRequest(bmcEvent("donation.refunded", { status: "refunded" })), env)).status, 200);
  const goal = await readGoal(env);
  assert.equal(goal.raised, 0);
  assert.equal(goal.supporters, 0);
});

test("buy me a coffee refund that arrives before the donation keeps it out of the total", async () => {
  const env = environment();
  assert.equal((await worker.fetch(await bmcRequest(bmcEvent("donation.refunded", { status: "refunded" })), env)).status, 200);
  assert.equal((await worker.fetch(await bmcRequest(bmcEvent("donation.created", {})), env)).status, 200);
  const goal = await readGoal(env);
  assert.equal(goal.raised, 0);
  assert.equal(goal.supporters, 0);
});

test("buy me a coffee rejects a bad signature", async () => {
  const env = environment();
  const response = await worker.fetch(await bmcRequest(bmcEvent("donation.created", {}), "other-secret"), env);
  assert.equal(response.status, 401);
  assert.equal((await readGoal(env)).raised, 0);
});

test("buy me a coffee ignores dashboard test events and memberships", async () => {
  const env = environment();
  await worker.fetch(await bmcRequest({ ...bmcEvent("donation.created", {}), live_mode: false }), env);
  await worker.fetch(await bmcRequest(bmcEvent("membership.started", { id: 5 })), env);
  assert.equal((await readGoal(env)).raised, 0);
});

test("ko-fi and buy me a coffee add up", async () => {
  const env = environment();
  await worker.fetch(kofiForm({ amount: "3.50" }), env);
  await worker.fetch(await bmcRequest(bmcEvent("donation.created", { id: 1, amount: 5 })), env);
  const goal = await readGoal(env);
  assert.equal(goal.raised, 8.5);
  assert.equal(goal.supporters, 2);
});

test("unknown routes return 404", async () => {
  const response = await worker.fetch(new Request("https://worker.test/other"), environment());
  assert.equal(response.status, 404);
});
