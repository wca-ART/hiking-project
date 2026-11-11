-- V0001__baseline.sql —— 基线（整合人 / F 维护）
-- 11 张业务表 + PostGIS 扩展 + 索引。所有 geometry 一律 WGS-84 / EPSG:4326。
-- 约定：表名小写下划线；状态、类型字段存 enums.md 中的大写英文码；时间用 TIMESTAMPTZ。
-- 分区说明：track_point 初期不分区（体量小），上线后数据量上来再按 captured_at 月分区，
--          分区改造由 F 负责，届时另起 V0xxx 迁移，勿在业务模块里动。

CREATE EXTENSION IF NOT EXISTS postgis;
CREATE EXTENSION IF NOT EXISTS btree_gist;
CREATE EXTENSION IF NOT EXISTS pgcrypto;

-- 通用 updated_at 自动维护
CREATE OR REPLACE FUNCTION set_updated_at() RETURNS trigger AS $$
BEGIN
    NEW.updated_at = now();
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

-- ========== 1. 用户 ==========
CREATE TABLE app_user (
    id                      BIGSERIAL PRIMARY KEY,
    username                VARCHAR(64)  NOT NULL UNIQUE,
    password_hash           VARCHAR(100) NOT NULL,
    role                    VARCHAR(16)  NOT NULL DEFAULT 'USER',
    real_name               VARCHAR(64),
    id_card_enc             TEXT,
    phone                   VARCHAR(32),
    emergency_contact_name  VARCHAR(64),
    emergency_contact_phone VARCHAR(32),
    privacy_scope           VARCHAR(16)  NOT NULL DEFAULT 'ADMIN',
    enabled                 BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at              TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at              TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE TRIGGER trg_app_user_updated BEFORE UPDATE ON app_user
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();
CREATE INDEX idx_app_user_role ON app_user (role);

-- ========== 2. 路线 ==========
CREATE TABLE route (
    id          BIGSERIAL PRIMARY KEY,
    name        VARCHAR(128) NOT NULL,
    difficulty  VARCHAR(16)  NOT NULL DEFAULT 'MEDIUM',
    description TEXT,
    geom        geometry(LineString, 4326),
    distance_m  INTEGER,
    status      VARCHAR(16)  NOT NULL DEFAULT 'ACTIVE',
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE TRIGGER trg_route_updated BEFORE UPDATE ON route
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();
CREATE INDEX idx_route_geom ON route USING GIST (geom);
CREATE INDEX idx_route_status ON route (status);

-- ========== 3. 风险点位 ==========
CREATE TABLE risk_point (
    id          BIGSERIAL PRIMARY KEY,
    route_id    BIGINT REFERENCES route (id),
    type        VARCHAR(24)  NOT NULL,
    level       VARCHAR(16)  NOT NULL DEFAULT 'MEDIUM',
    geom        geometry(Point, 4326) NOT NULL,
    description TEXT,
    image_url   VARCHAR(512),
    source      VARCHAR(16)  NOT NULL DEFAULT 'ADMIN',
    status      VARCHAR(16)  NOT NULL DEFAULT 'ACTIVE',
    valid_from  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    valid_to    TIMESTAMPTZ  NOT NULL DEFAULT (now() + interval '30 days'),
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE TRIGGER trg_risk_point_updated BEFORE UPDATE ON risk_point
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();
CREATE INDEX idx_risk_point_geom ON risk_point USING GIST (geom);
CREATE INDEX idx_risk_point_route ON risk_point (route_id);
CREATE INDEX idx_risk_point_valid ON risk_point (status, valid_to);

-- ========== 4. 备案 ==========
CREATE TABLE filing (
    id                    BIGSERIAL PRIMARY KEY,
    user_id               BIGINT NOT NULL REFERENCES app_user (id),
    route_id              BIGINT REFERENCES route (id),
    custom_geom           geometry(LineString, 4326),
    plan_start_at         TIMESTAMPTZ NOT NULL,
    plan_end_at           TIMESTAMPTZ NOT NULL,
    status                VARCHAR(16) NOT NULL DEFAULT 'DRAFT',
    receipt_no            VARCHAR(32) UNIQUE,
    remark                VARCHAR(512),
    check_in_interval_min INTEGER     NOT NULL DEFAULT 30,
    next_check_in_at      TIMESTAMPTZ,
    last_check_in_at      TIMESTAMPTZ,
    created_at            TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at            TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT chk_filing_period CHECK (plan_end_at > plan_start_at)
);
CREATE TRIGGER trg_filing_updated BEFORE UPDATE ON filing
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();
CREATE INDEX idx_filing_user ON filing (user_id, created_at DESC);
CREATE INDEX idx_filing_status ON filing (status);
CREATE INDEX idx_filing_period ON filing (plan_start_at, plan_end_at);
CREATE INDEX idx_filing_next_check ON filing (status, next_check_in_at);

-- ========== 5. 同行人 ==========
CREATE TABLE companion (
    id           BIGSERIAL PRIMARY KEY,
    filing_id    BIGINT NOT NULL REFERENCES filing (id) ON DELETE CASCADE,
    user_id      BIGINT NOT NULL REFERENCES app_user (id),
    status       VARCHAR(16) NOT NULL DEFAULT 'PENDING',
    invited_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    confirmed_at TIMESTAMPTZ,
    CONSTRAINT uq_companion UNIQUE (filing_id, user_id)
);
CREATE INDEX idx_companion_user ON companion (user_id, status);

-- ========== 6. 轨迹 ==========
CREATE TABLE track (
    id          BIGSERIAL PRIMARY KEY,
    filing_id   BIGINT NOT NULL UNIQUE REFERENCES filing (id) ON DELETE CASCADE,
    geom        geometry(LineString, 4326),
    start_at    TIMESTAMPTZ,
    end_at      TIMESTAMPTZ,
    point_count INTEGER NOT NULL DEFAULT 0,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_track_geom ON track USING GIST (geom);

-- ========== 7. 轨迹点 ==========
CREATE TABLE track_point (
    id              BIGSERIAL PRIMARY KEY,
    filing_id       BIGINT NOT NULL REFERENCES filing (id) ON DELETE CASCADE,
    seq             INTEGER,
    geom            geometry(Point, 4326) NOT NULL,
    altitude        NUMERIC(8, 2),
    accuracy        NUMERIC(8, 2),
    captured_at     TIMESTAMPTZ NOT NULL,
    client_point_id VARCHAR(64) NOT NULL,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_track_point_client UNIQUE (filing_id, client_point_id)
);
CREATE INDEX idx_track_point_filing ON track_point (filing_id, captured_at);
CREATE INDEX idx_track_point_geom ON track_point USING GIST (geom);

-- ========== 8. 预警 ==========
CREATE TABLE warning (
    id           BIGSERIAL PRIMARY KEY,
    type         VARCHAR(24) NOT NULL,
    level        VARCHAR(16) NOT NULL DEFAULT 'MEDIUM',
    title        VARCHAR(128) NOT NULL,
    content      TEXT        NOT NULL,
    route_id     BIGINT REFERENCES route (id),
    status       VARCHAR(24) NOT NULL DEFAULT 'DRAFT',
    valid_from   TIMESTAMPTZ NOT NULL DEFAULT now(),
    valid_to     TIMESTAMPTZ NOT NULL DEFAULT (now() + interval '1 day'),
    published_at TIMESTAMPTZ,
    created_by   BIGINT REFERENCES app_user (id),
    created_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at   TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE TRIGGER trg_warning_updated BEFORE UPDATE ON warning
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();
CREATE INDEX idx_warning_status ON warning (status, published_at DESC);
CREATE INDEX idx_warning_valid ON warning (valid_from, valid_to);

-- ========== 9. 预警触达 ==========
CREATE TABLE warning_hit (
    id          BIGSERIAL PRIMARY KEY,
    warning_id  BIGINT NOT NULL REFERENCES warning (id) ON DELETE CASCADE,
    user_id     BIGINT NOT NULL REFERENCES app_user (id),
    filing_id   BIGINT REFERENCES filing (id),
    status      VARCHAR(16) NOT NULL DEFAULT 'SENT',
    fail_reason VARCHAR(255),
    sent_at     TIMESTAMPTZ NOT NULL DEFAULT now(),
    acked_at    TIMESTAMPTZ,
    CONSTRAINT uq_warning_hit UNIQUE (warning_id, user_id)
);
CREATE INDEX idx_warning_hit_user ON warning_hit (user_id, sent_at DESC);

-- ========== 10. 异常事件 ==========
CREATE TABLE anomaly_event (
    id           BIGSERIAL PRIMARY KEY,
    filing_id    BIGINT NOT NULL REFERENCES filing (id) ON DELETE CASCADE,
    user_id      BIGINT NOT NULL REFERENCES app_user (id),
    type         VARCHAR(24) NOT NULL,
    severity     VARCHAR(16) NOT NULL DEFAULT 'MEDIUM',
    status       VARCHAR(16) NOT NULL DEFAULT 'OPEN',
    detail       TEXT,
    triggered_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    disposed_at  TIMESTAMPTZ,
    dispose_note VARCHAR(512),
    dispose_by   BIGINT REFERENCES app_user (id)
);
CREATE INDEX idx_anomaly_status ON anomaly_event (status, triggered_at DESC);
CREATE INDEX idx_anomaly_filing ON anomaly_event (filing_id, type, triggered_at DESC);

-- ========== 11. 审计日志 ==========
CREATE TABLE audit_log (
    id          BIGSERIAL PRIMARY KEY,
    actor_id    BIGINT,
    actor_name  VARCHAR(64),
    action      VARCHAR(64) NOT NULL,
    target_type VARCHAR(64),
    target_id   VARCHAR(64),
    result      VARCHAR(16),
    ip          VARCHAR(64),
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_audit_created ON audit_log (created_at DESC);
CREATE INDEX idx_audit_actor ON audit_log (actor_id, created_at DESC);