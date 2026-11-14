-- V1001__afw_init.sql —— A 的号段起点（账号 / 备案 / 同行人 / 预警）
-- 基线 V0001 已经建好表结构；A 的后续增量一律从这里递增：V1002、V1003……
-- 注意：不要使用 V2xx（B）、V3xx（F）、V0xx（基线）号段，否则 Flyway 会撞号。

-- 登录安全：连续失败计数与锁定时间（params.md 的 LOGIN_MAX_FAIL / 15 分钟锁）
ALTER TABLE app_user ADD COLUMN IF NOT EXISTS fail_count INTEGER NOT NULL DEFAULT 0;
ALTER TABLE app_user ADD COLUMN IF NOT EXISTS locked_until TIMESTAMPTZ;
ALTER TABLE app_user ADD COLUMN IF NOT EXISTS last_login_at TIMESTAMPTZ;

-- 备案检索常用组合索引（管理端按状态 + 时间倒序翻页）
CREATE INDEX IF NOT EXISTS idx_filing_status_period
    ON filing (status, plan_start_at DESC);

-- 回执编号前缀查询（HB + yyyyMMdd）
CREATE INDEX IF NOT EXISTS idx_filing_receipt_prefix
    ON filing (receipt_no varchar_pattern_ops);