CREATE TABLE IF NOT EXISTS donations (
  id TEXT PRIMARY KEY,
  source TEXT NOT NULL,
  day TEXT NOT NULL,
  amount_usd REAL NOT NULL,
  refunded INTEGER NOT NULL DEFAULT 0
);
CREATE INDEX IF NOT EXISTS donations_day ON donations (day);
