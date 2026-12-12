# Levyra donation goal worker

Cloudflare Worker that counts today's Ko-fi and Buy Me a Coffee donations and
serves the daily goal to Levyra on Android, Windows and Linux.

## Routes

- `GET /v1/goal` returns
  `{"schemaVersion":1,"date":"YYYY-MM-DD","goal":50,"raised":12.5,"supporters":3,"currency":"USD"}`.
  The day is UTC. Responses are cacheable for 60 seconds.
- `POST /webhooks/kofi` receives Ko-fi webhooks. The body is the form field
  `data` holding JSON, or raw JSON. The request is accepted only when
  `verification_token` matches the `KOFI_VERIFICATION_TOKEN` secret. Only
  `Donation` and `Subscription` payments are counted. Ko-fi retries until it
  gets a 200, so duplicates are dropped by `kofi_transaction_id`.
- `POST /webhooks/bmc` receives Buy Me a Coffee webhooks. The request is
  accepted only when `x-signature-sha256` is the hex HMAC-SHA256 of the raw
  body keyed with the `BMC_SIGNING_SECRET` secret. Test events
  (`live_mode: false`) are ignored. `donation.created` with status
  `succeeded` is counted once per donation id, and `donation.refunded`
  removes it from the total.

Amounts in other currencies are converted with the fixed rates in
`USD_RATES` (US dollars per unit). A payment in a currency missing from that
table is not counted.

## Configuration

| Name | Kind | Meaning |
| --- | --- | --- |
| `DB` | D1 binding | Database created from `schema.sql` |
| `GOAL_USD` | var | Daily goal in US dollars |
| `USD_RATES` | var | JSON map of currency code to US dollars |
| `KOFI_VERIFICATION_TOKEN` | secret | Ko-fi webhook verification token |
| `BMC_SIGNING_SECRET` | secret | Buy Me a Coffee webhook signing secret |

Secrets are set with `wrangler secret put` and never committed.

## Deploy

```bash
npx wrangler@4 d1 create levyra-donations
npx wrangler@4 d1 execute levyra-donations --remote --file schema.sql
npx wrangler@4 deploy
npx wrangler@4 secret put KOFI_VERIFICATION_TOKEN
npx wrangler@4 secret put BMC_SIGNING_SECRET
```

Then set the webhook URLs in the Ko-fi and Buy Me a Coffee dashboards to
`https://<worker host>/webhooks/kofi` and `https://<worker host>/webhooks/bmc`,
and set `DONATION_GOAL_URL` in
`app/src/main/java/com/luc4n3x/levyra/data/donation/DonationGoal.kt` to
`https://<worker host>/v1/goal`. While that constant is blank the apps hide the
goal. F-Droid builds never request it.

## Tests

```bash
npm test
```
