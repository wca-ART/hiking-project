-- V3001__anomaly_init.sql —— F 的号段起点（异常引擎 / 数据平台）
-- 增量从 V3002 起递增。

-- 同一备案 + 同一类型 + 同一未处置状态只允许一条，防重复告警刷屏。
CREATE UNIQUE INDEX IF NOT EXISTS uq_anomaly_open_once
    ON anomaly_event (filing_id, type)
    WHERE status = 'OPEN';

-- 异常看板默认按「未处置 + 严重度」排序
CREATE INDEX IF NOT EXISTS idx_anomaly_board
    ON anomaly_event (status, severity, triggered_at DESC);