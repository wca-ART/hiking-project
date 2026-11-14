-- 修复与补齐需求（2026-11-11）：
--   R2 昵称 / 多紧急联系人、R3 超级管理员、R13 状态通知、R18 预警更正、
--   R20 触达统计、R21 天气预警源、R22 打卡记录、R25/R26 最后位置与回放、R27 升级通知。
-- 全部使用 add column if not exists / create table if not exists，可在已有库上重复执行。

-- ---------- 用户 ----------
alter table app_user add column if not exists nickname varchar(64);
alter table app_user add column if not exists super_admin boolean not null default false;
update app_user set super_admin = true where role = 'ADMIN' and super_admin = false
  and id = (select min(id) from app_user where role = 'ADMIN');

create table if not exists emergency_contact (
    id          bigserial primary key,
    user_id     bigint       not null references app_user (id),
    name        varchar(64)  not null,
    phone       varchar(32)  not null,
    relation    varchar(32),
    created_at  timestamptz  not null default now()
);
create index if not exists idx_emergency_contact_user on emergency_contact (user_id);

-- ---------- 备案 ----------
alter table filing add column if not exists last_lng double precision;
alter table filing add column if not exists last_lat double precision;
alter table filing add column if not exists last_accuracy double precision;
alter table filing add column if not exists last_reported_at timestamptz;
create sequence if not exists filing_receipt_seq start 1;
create unique index if not exists uq_filing_receipt_no on filing (receipt_no) where receipt_no is not null;

-- 打卡记录（R22：时间/坐标/海拔/精度，只增不改）
create table if not exists check_in (
    id          bigserial primary key,
    filing_id   bigint      not null,
    user_id     bigint      not null,
    lng         double precision,
    lat         double precision,
    altitude    numeric(10, 2),
    accuracy    numeric(10, 2),
    created_at  timestamptz not null default now()
);
create index if not exists idx_check_in_filing on check_in (filing_id, created_at desc);

-- 备案变更日志（R15）
create table if not exists filing_change_log (
    id          bigserial primary key,
    filing_id   bigint      not null,
    user_id     bigint,
    action      varchar(32) not null,
    field       varchar(64),
    old_value   text,
    new_value   text,
    created_at  timestamptz not null default now()
);
create index if not exists idx_filing_change_log_filing on filing_change_log (filing_id, created_at);

-- 站内通知（R13 / R17 / R27）
create table if not exists notification (
    id          bigserial primary key,
    user_id     bigint       not null,
    type        varchar(32)  not null,
    title       varchar(128) not null,
    content     text         not null,
    ref_type    varchar(32),
    ref_id      bigint,
    status      varchar(16)  not null default 'UNREAD',
    created_at  timestamptz  not null default now(),
    read_at     timestamptz
);
create index if not exists idx_notification_user on notification (user_id, created_at desc);

-- ---------- 风险点反馈审核（R9 / R10）----------
alter table feedback add column if not exists review_note varchar(255);
alter table feedback add column if not exists result_point_id bigint;
create index if not exists idx_feedback_status on feedback (status, created_at desc);

-- ---------- 预警 ----------
alter table warning add column if not exists source varchar(16) not null default 'MANUAL';
alter table warning add column if not exists corrected_from bigint;
alter table warning add column if not exists corrected_at timestamptz;

-- ---------- 天气预警源 ----------
create table if not exists weather_alert_raw (
    id           bigserial primary key,
    provider     varchar(64)  not null,
    payload      text         not null,
    matched      int          not null default 0,
    created_at   timestamptz  not null default now()
);
-- 异常事件按严重程度排序（R30）：HIGH > MEDIUM > LOW，再按触发时间倒序
alter table anomaly_event add column if not exists severity_rank smallint not null default 0;
update anomaly_event set severity_rank = case severity when 'HIGH' then 3 when 'MEDIUM' then 2 when 'LOW' then 1 else 0 end
 where severity_rank = 0;
create index if not exists idx_anomaly_order on anomaly_event (status, severity_rank desc, triggered_at desc);
