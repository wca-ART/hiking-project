# 坐标与地图约定

## 1. 基准

| 层 | 坐标系统 | 说明 |
|---|---|---|
| 数据库 | **WGS-84**（EPSG:4326） | 所有 geometry 列都是 `geometry(...,4326)`，入库即 WGS-84 |
| 后端接口 | **WGS-84** | 出入参 `lng`/`lat` 十进制度，都是 WGS-84。**不做任何隐式转换** |
| App 端定位 | WGS-84（GPS 原始） | `uni.getLocation` 在部分平台/国内地图 SDK 下会返回 GCJ-02，**必须显式判断并转换** |
| App 端地图/离线瓦片 | WGS-84 | 用 MapLibre + PMTiles，瓦片本身是 WGS-84，不做偏移 |
| Web 管理端 | WGS-84 | Leaflet/MapLibre 直接用 WGS-84 底图 |

## 2. 转换规则

- 只有一种转换方向需要实现：**GCJ-02 → WGS-84**（GCJ 偏移不可逆，用迭代近似，误差 <1m 即可）。
- 转换函数放在：`app/uni_modules/trail-core/utssdk/coord.uts`（D 维护）与 `web/src/utils/coord.ts`（E 维护）。
- 如果用了 GCJ-02 底图（如高德/腾讯瓦片），显示前把 WGS-84 → GCJ-02（正向公式），**但绝不允许把 GCJ 坐标写进数据库**。

## 3. 接口参数命名

- 一律 `lng`（经度，X）在前、`lat`（纬度，Y）在后，**不要用 lon/latitude/x/y 混搭**。
- 批量轨迹点：`points: [{ clientPointId, lng, lat, altitude, accuracy, capturedAt }]`。

## 4. 精度与容差

| 场景 | 容差 |
|---|---|
| 入库精度 | 保留 7 位小数（≈1cm） |
| 偏离判定 | 200m（见 params.md） |
| 轨迹抽稀 | 5m（RDP） |
| 离线围栏 | 300m |
| 判定距离用 `ST_Distance(geography)` | 单位米，勿用 `ST_Distance(geometry)`（那是度） |

## 5. 常见事故（血泪清单）

1. 用 `ST_Distance(geom, geom)` 直接比 200 —— 得到的是**度**，200 度等于绕地球 5 圈，判定永不触发。
   正确写法：`ST_Distance(a::geography, b::geography) > 200` 或 `ST_DWithin(a::geography, b::geography, 200)`。
2. App 端把 GCJ-02 点位直接上传，管理端地图上整体偏移 300–500m。
3. 导入 GPX 未校验：GPX 的 `<trkpt lat="" lon="">` 是 lat 在前，抄错就上下颠倒。
4. 经度写进纬度字段：China 的经度 100+、纬度 20–50，用这个范围做兜底校验。