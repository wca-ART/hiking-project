-- dev_seed.sql —— 演示数据（手动执行，不进 Flyway）
-- 用法：psql -h localhost -U hiking -d hiking -f db/seed/dev_seed.sql
-- 注意：管理员账号不在这里创建，由后端启动时的 AdminInitializer 用 BCrypt 生成，
--       默认 admin / Admin@123456（首次启动日志里会打印，登录后请立刻改密码）。

-- 1) 三条演示路线（WGS-84）
INSERT INTO route (name, difficulty, description, geom, distance_m, status)
VALUES
('西湖群山人字线', 'EASY', '经典入门线，石板路为主，全程有信号。',
 ST_GeomFromText('LINESTRING(120.1150 30.2400, 120.1220 30.2435, 120.1310 30.2450, 120.1380 30.2405, 120.1340 30.2350)', 4326), 6800, 'ACTIVE'),
('午潮山北坡线', 'MEDIUM', '碎石坡与竹林交替，雨季注意落石。',
 ST_GeomFromText('LINESTRING(120.0450 30.1820, 120.0510 30.1880, 120.0575 30.1930, 120.0630 30.1900, 120.0610 30.1830)', 4326), 9400, 'ACTIVE'),
('九龙山脊环线', 'HARD', '连续爬升 900m，山脊无遮挡，中段无信号。',
 ST_GeomFromText('LINESTRING(120.2100 30.3100, 120.2180 30.3180, 120.2270 30.3150, 120.2320 30.3060, 120.2230 30.3010, 120.2130 30.3040)', 4326), 14200, 'ACTIVE');

-- 2) 风险点位：有效期覆盖未来 30 天，直接挂在路线上
INSERT INTO risk_point (route_id, type, level, geom, description, source, status, valid_from, valid_to)
VALUES
((SELECT id FROM route WHERE name = '午潮山北坡线'), 'ROCKFALL', 'HIGH',
 ST_GeomFromText('POINT(120.0510 30.1880)', 4326), '雨季落石频发，建议靠内侧通过', 'ADMIN', 'ACTIVE', now(), now() + interval '30 days'),
((SELECT id FROM route WHERE name = '午潮山北坡线'), 'FLASH_FLOOD', 'MEDIUM',
 ST_GeomFromText('POINT(120.0575 30.1930)', 4326), '溪谷涉水点，暴雨后水位暴涨', 'ADMIN', 'ACTIVE', now(), now() + interval '30 days'),
((SELECT id FROM route WHERE name = '九龙山脊环线'), 'LOST_SIGNAL', 'HIGH',
 ST_GeomFromText('POINT(120.2180 30.3180)', 4326), '山脊中段无手机信号，请提前下载离线地图', 'ADMIN', 'ACTIVE', now(), now() + interval '30 days'),
((SELECT id FROM route WHERE name = '九龙山脊环线'), 'STEEP', 'MEDIUM',
 ST_GeomFromText('POINT(120.2270 30.3150)', 4326), '陡坡需手脚并用，雨天湿滑', 'ADMIN', 'ACTIVE', now(), now() + interval '30 days'),
((SELECT id FROM route WHERE name = '西湖群山人字线'), 'ANIMAL', 'LOW',
 ST_GeomFromText('POINT(120.1310 30.2450)', 4326), '偶有野猪出没，勿单独夜行', 'ADMIN', 'ACTIVE', now(), now() + interval '30 days');

-- 3) 一条已备案的演示数据（需要先有普通用户，按需打开）
-- INSERT INTO filing (user_id, route_id, plan_start_at, plan_end_at, status, receipt_no, check_in_interval_min)
-- VALUES ((SELECT id FROM app_user WHERE username = 'demo'), (SELECT id FROM route WHERE name = '西湖群山人字线'),
--         now() + interval '1 day', now() + interval '1 day 6 hours', 'FILED', 'HB20261108001', 30);