# 业务参数（唯一真相源，冻结值）

> 任何一方要改这里，必须走 PR 并同步改 `backend` 常量类、App 端配置、Web 字典。
> 代码里的常量位置：`backend/common/src/main/java/com/hiking/common/Constants.java`

## 1. 定期打卡（需求 22/23/24）

| 参数 | 值 | 说明 |
|---|---|---|
| `CHECK_IN_INTERVAL_MIN` | 30 | 默认打卡间隔（分钟），用户可在备案时改，范围 15–120 |
| `CHECK_IN_GRACE_MIN` | 15 | 应打卡时间后的宽限期，宽限期内不判超时 |
| `CHECK_IN_ESCALATE_MIN` | 30 | 宽限期结束后再等 30 分钟仍无响应 → 升级通知紧急联系人 + 管理端 |

时间线：`计划打卡时间 T` → `T+15min` 判定超时（提醒本人）→ `T+45min` 升级通知。

## 2. 偏离路线（需求 24）

| 参数 | 值 | 说明 |
|---|---|---|
| `DEVIATION_DISTANCE_M` | 200 | 距离路线中心线超过 200m 视为偏离 |
| `DEVIATION_MIN_POINTS` | 3 | 连续 3 个轨迹点都偏离才判定 |
| `DEVIATION_MIN_MINUTES` | 10 | 或持续偏离满 10 分钟（两者满足其一） |

抗漂移：单点 GPS 精度差于 `GPS_ACCURACY_BAD_M = 100` 的点不参与偏离判定。

## 3. 长时间静止（C 级需求）

| 参数 | 值 | 说明 |
|---|---|---|
| `STILL_MINUTES` | 60 | 连续 60 分钟 |
| `STILL_RADIUS_M` | 100 | 位移小于 100m 视为静止 |

## 4. 定位与采集（需求 23）

| 参数 | 值 | 说明 |
|---|---|---|
| `LOCATION_INTERVAL_FAST_S` | 60 | 标准档采集间隔（秒） |
| `LOCATION_INTERVAL_SAVER_S` | 300 | 省电档采集间隔（秒） |
| `BATTERY_LOW_PCT` | 20 | 低于 20% 自动切省电档 |
| `TRACK_UPLOAD_BATCH` | 20 | 每攒 20 个点或 5 分钟上传一次 |

## 5. 地理

| 参数 | 值 | 说明 |
|---|---|---|
| `OFFLINE_GEOFENCE_RADIUS_M` | 300 | 离线围栏半径（无网也要能本地提醒） |
| `TRACK_SIMPLIFY_M` | 5 | 轨迹回放抽稀容差（RDP 算法） |
| `NEARBY_DEFAULT_RADIUS_M` | 1000 | 附近风险点默认查询半径 |
| `RISK_POINT_DEFAULT_VALID_DAYS` | 30 | 新建点位默认有效期 |

## 6. 安全

| 参数 | 值 | 说明 |
|---|---|---|
| `JWT_ACCESS_TTL_MIN` | 120 | access token 有效期 2 小时 |
| `JWT_REFRESH_TTL_DAYS` | 7 | refresh token 7 天 |
| `PASSWORD_MIN_LEN` | 8 | 密码最短 8 位 |
| `LOGIN_MAX_FAIL` | 5 | 连续失败 5 次锁定 15 分钟 |

## 7. 分页

| 参数 | 值 |
|---|---|
| `PAGE_DEFAULT_SIZE` | 20 |
| `PAGE_MAX_SIZE` | 100 |