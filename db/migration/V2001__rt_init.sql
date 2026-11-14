-- V2001__rt_init.sql —— B 的号段起点（路线 / 风险点位 / 轨迹 / 用户反馈）
-- 基线 V0001 已建 route、risk_point、track、track_point；B 的增量从 V2002 起递增。

-- 用户反馈表：出行者上报「这里塌方了/有落石」，管理端审核后合并为正式风险点位。
CREATE TABLE IF NOT EXISTS feedback (
    id          BIGSERIAL PRIMARY KEY,
    user_id     BIGINT      NOT NULL REFERENCES app_user (id),
    filing_id   BIGINT      REFERENCES filing (id),
    type        VARCHAR(24) NOT NULL DEFAULT 'OTHER',
    geom        geometry(Point, 4326) NOT NULL,
    content     VARCHAR(512),
    image_url   VARCHAR(512),
    status      VARCHAR(16) NOT NULL DEFAULT 'PENDING',
    merged_point_id BIGINT  REFERENCES risk_point (id),
    reviewed_by BIGINT      REFERENCES app_user (id),
    reviewed_at TIMESTAMPTZ,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX IF NOT EXISTS idx_feedback_status ON feedback (status, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_feedback_geom ON feedback USING GIST (geom);

-- 附近点位查询走「状态 + 有效期 + 空间」三件套
CREATE INDEX IF NOT EXISTS idx_risk_point_active_geom
    ON risk_point USING GIST (geom) WHERE status = 'ACTIVE';

-- 轨迹回放按备案取点
CREATE INDEX IF NOT EXISTS idx_track_point_order
    ON track_point (filing_id, captured_at, id);