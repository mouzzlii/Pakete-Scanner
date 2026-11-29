PRAGMA foreign_keys = ON;

CREATE TABLE IF NOT EXISTS shops (
  id TEXT PRIMARY KEY,
  shop_code TEXT NOT NULL UNIQUE,
  display_name TEXT NOT NULL CHECK(length(display_name) BETWEEN 1 AND 120),
  created_at INTEGER NOT NULL
);

CREATE TABLE IF NOT EXISTS users (
  id TEXT PRIMARY KEY,
  shop_id TEXT NOT NULL REFERENCES shops(id) ON DELETE CASCADE,
  username TEXT NOT NULL CHECK(length(username) BETWEEN 3 AND 40),
  password_salt TEXT NOT NULL,
  password_hash TEXT NOT NULL,
  role TEXT NOT NULL CHECK(role IN ('ADMINISTRATOR', 'EMPLOYEE')),
  active INTEGER NOT NULL DEFAULT 1 CHECK(active IN (0, 1)),
  created_at INTEGER NOT NULL,
  UNIQUE(shop_id, username)
);

CREATE TABLE IF NOT EXISTS sessions (
  token_hash TEXT PRIMARY KEY,
  user_id TEXT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  created_at INTEGER NOT NULL,
  expires_at INTEGER NOT NULL,
  revoked_at INTEGER
);
CREATE INDEX IF NOT EXISTS sessions_user_idx ON sessions(user_id);

CREATE TABLE IF NOT EXISTS invites (
  token_hash TEXT PRIMARY KEY,
  shop_id TEXT NOT NULL REFERENCES shops(id) ON DELETE CASCADE,
  role TEXT NOT NULL DEFAULT 'EMPLOYEE' CHECK(role = 'EMPLOYEE'),
  created_by TEXT NOT NULL REFERENCES users(id),
  created_at INTEGER NOT NULL,
  expires_at INTEGER NOT NULL,
  used_at INTEGER
);
CREATE INDEX IF NOT EXISTS invites_shop_idx ON invites(shop_id, expires_at);

CREATE TABLE IF NOT EXISTS parcels (
  id TEXT PRIMARY KEY,
  shop_id TEXT NOT NULL REFERENCES shops(id) ON DELETE CASCADE,
  tracking_number TEXT NOT NULL CHECK(length(tracking_number) BETWEEN 1 AND 120),
  carrier_id TEXT NOT NULL CHECK(carrier_id IN ('AUSTRIAN_POST','DPD','GLS','HERMES','UPS','DHL','FEDEX','OTHER')),
  status TEXT NOT NULL CHECK(status IN ('DRAFT','ACCEPTED','AWAITING_CARRIER','RECEIVED','HANDED_TO_CUSTOMER','HANDED_TO_CARRIER')),
  created_by TEXT NOT NULL REFERENCES users(id),
  created_at INTEGER NOT NULL,
  updated_at INTEGER NOT NULL,
  UNIQUE(shop_id, tracking_number)
);
CREATE INDEX IF NOT EXISTS parcels_shop_updated_idx ON parcels(shop_id, updated_at);

CREATE TABLE IF NOT EXISTS partner_connections (
  shop_id TEXT NOT NULL REFERENCES shops(id) ON DELETE CASCADE,
  carrier_id TEXT NOT NULL CHECK(carrier_id IN ('AUSTRIAN_POST','DPD','GLS','HERMES','UPS','DHL','FEDEX','OTHER')),
  state TEXT NOT NULL CHECK(state IN ('NOT_CONFIGURED','AWAITING_PARTNER_APPROVAL','CREDENTIALS_REQUIRED','TEST_CONNECTED','PRODUCTION_CONNECTED','TEMPORARILY_UNAVAILABLE','REVOKED')),
  enabled_operations_json TEXT NOT NULL DEFAULT '[]',
  last_verified_at INTEGER,
  updated_at INTEGER NOT NULL,
  PRIMARY KEY(shop_id, carrier_id)
);

CREATE TABLE IF NOT EXISTS print_jobs (
  id TEXT PRIMARY KEY,
  shop_id TEXT NOT NULL REFERENCES shops(id) ON DELETE CASCADE,
  created_by TEXT NOT NULL REFERENCES users(id),
  idempotency_key TEXT NOT NULL,
  parcel_ids_json TEXT NOT NULL,
  source_device_id TEXT NOT NULL,
  local_document_ref TEXT NOT NULL,
  status TEXT NOT NULL CHECK(status IN ('QUEUED','SUBMITTED_TO_ANDROID_PRINT','CONFIRMED','FAILED','CANCELLED')),
  created_at INTEGER NOT NULL,
  updated_at INTEGER NOT NULL,
  UNIQUE(shop_id, idempotency_key)
);
CREATE INDEX IF NOT EXISTS print_jobs_shop_created_idx ON print_jobs(shop_id, created_at);

CREATE TABLE IF NOT EXISTS audit_events (
  id TEXT PRIMARY KEY,
  shop_id TEXT NOT NULL REFERENCES shops(id) ON DELETE CASCADE,
  actor_user_id TEXT NOT NULL REFERENCES users(id),
  action TEXT NOT NULL CHECK(action IN (
    'MEMBER_SIGNED_IN','MEMBER_DEACTIVATED','PARCEL_SCANNED','PARCEL_REVIEWED',
    'PARCEL_ACCEPTED','PARCEL_PICKUP_AUTHORIZED','PARCEL_HANDED_TO_CUSTOMER',
    'CARRIER_DELIVERY_RECORDED','CARRIER_COLLECTION_RECORDED',
    'PRINT_JOB_QUEUED','PRINT_JOB_SUBMITTED','PRINT_JOB_FAILED',
    'PARTNER_CONNECTION_CHANGED','SHOP_SETTINGS_CHANGED'
  )),
  subject_reference TEXT,
  occurred_at INTEGER NOT NULL,
  outcome_code TEXT CHECK(outcome_code IS NULL OR length(outcome_code) <= 64)
);
CREATE INDEX IF NOT EXISTS audit_events_shop_time_idx ON audit_events(shop_id, occurred_at);

CREATE TABLE IF NOT EXISTS login_attempts (
  attempt_key TEXT NOT NULL,
  attempted_at INTEGER NOT NULL
);
CREATE INDEX IF NOT EXISTS login_attempts_key_time_idx ON login_attempts(attempt_key, attempted_at);
