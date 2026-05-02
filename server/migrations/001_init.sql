-- PilgerRadar – PostgreSQL Schema (optional production persistence)
-- Run this migration once DATABASE_URL is configured in the server environment.
-- The server runs in-memory mode by default; this schema enables full persistence.

-- Enable PostGIS if available (optional for geospatial queries)
-- CREATE EXTENSION IF NOT EXISTS postgis;

-- ─── Pilgrims ─────────────────────────────────────────────────────────────────

CREATE TABLE IF NOT EXISTS pilgrims (
    socket_id    VARCHAR(64)  PRIMARY KEY,
    user_id      VARCHAR(64),
    display_name VARCHAR(50)  NOT NULL DEFAULT 'Pilgrim',
    lat          DOUBLE PRECISION NOT NULL,
    lng          DOUBLE PRECISION NOT NULL,
    bearing      REAL         NOT NULL DEFAULT 0,
    speed        REAL         NOT NULL DEFAULT 0,
    accuracy     REAL         NOT NULL DEFAULT 0,
    route        VARCHAR(32)  NOT NULL DEFAULT 'frances',
    emoji        VARCHAR(8)   NOT NULL DEFAULT '🐚',
    flag         VARCHAR(4),
    is_anonymous BOOLEAN      NOT NULL DEFAULT TRUE,
    progress     REAL         NOT NULL DEFAULT 0,
    updated_at   BIGINT       NOT NULL,
    joined_at    BIGINT       NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_pilgrims_route ON pilgrims (route);
CREATE INDEX IF NOT EXISTS idx_pilgrims_updated ON pilgrims (updated_at);

-- ─── Chat Messages ────────────────────────────────────────────────────────────

CREATE TABLE IF NOT EXISTS chat_messages (
    id          VARCHAR(64)  PRIMARY KEY,
    text        TEXT         NOT NULL,
    sender      VARCHAR(50)  NOT NULL,
    flag        VARCHAR(4),
    route       VARCHAR(32)  NOT NULL,
    lat         DOUBLE PRECISION,
    lng         DOUBLE PRECISION,
    timestamp   BIGINT       NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_chat_route ON chat_messages (route);
CREATE INDEX IF NOT EXISTS idx_chat_timestamp ON chat_messages (timestamp);

-- ─── POI Cache ────────────────────────────────────────────────────────────────

CREATE TABLE IF NOT EXISTS poi_cache (
    route_id    VARCHAR(32)  PRIMARY KEY,
    payload     TEXT         NOT NULL,
    cached_at   BIGINT       NOT NULL
);

-- ─── Pilgrim Stats (optional analytics) ──────────────────────────────────────

CREATE TABLE IF NOT EXISTS pilgrim_stats (
    user_id          VARCHAR(64)  PRIMARY KEY,
    total_km         DOUBLE PRECISION NOT NULL DEFAULT 0,
    active_days      INTEGER      NOT NULL DEFAULT 0,
    routes_visited   TEXT         NOT NULL DEFAULT '',
    pilgrims_met     INTEGER      NOT NULL DEFAULT 0,
    chat_sent        INTEGER      NOT NULL DEFAULT 0,
    first_session_at BIGINT,
    last_session_at  BIGINT
);
