# 后端联调清单（App 当前所需接口）

> 适用版本：徒步报备 App `v0.2.x`（Mock 阶段）
> 契约真相源：`docs/contracts/openapi.yaml`
> App 的 Base URL：`BASE_URL + /api/v1`（`app/api/env.uts`）
> 当前状态：`USE_MOCK = true`，App 不访问真实后端；以下是切 P4 时需要后端确认/补齐的清单。

---

## 0. 通用约定

### 0.1 响应包

所有接口统一返回：

```json
{
  "code": 0,
  "message": "ok",
  "data": {},
  "traceId": "..."
}
```

- `code = 0` 表示成功；非 0 由 App 弹业务提示。
- HTTP 401 由 App 尝试 `refreshToken` 续期；token 确认失效时清本地登录态；刷新时断网则保留 token。
- HTTP 5xx 由 App 统一提示“服务器开小差了，请稍后再试”。

### 0.2 鉴权

- 除登录、注册、刷新外，均带：
  `Authorization: Bearer <accessToken>`
- App 本地 token key：`hiking.token` / `hiking.refresh`。

### 0.3 分页

- 请求：`page` 从 1 开始，`size` 默认 20。
- 响应：`{ total, page, size, list }`。

### 0.4 时间与坐标

- 时间：ISO-8601，例如 `2026-11-14T08:30:00+08:00`。
- 坐标：WGS-84，`[lng, lat]`，`lng` 在前。
- App 不做隐式 GCJ-02 转换。

### 0.5 状态枚举

| 类型 | 值 |
|---|---|
| 报备状态 | `DRAFT` / `SUBMITTED` / `FILED` / `ONGOING` / `DONE` / `CANCELED` |
| 同行人状态 | `PENDING` / `CONFIRMED` / `REJECTED` |
| 风险等级 | `LOW` / `MEDIUM` / `HIGH` |
| 难度 | `EASY` / `MEDIUM` / `HARD` / `EXTREME` |

---

## 1. 已调用接口（App 现有代码）

### 1.1 认证与个人信息

| 方法 | 路径 | 请求关键字段 | 响应 `data` 关键字段 | 说明 |
|---|---|---|---|---|
| POST | `/api/v1/app/auth/login` | `username`, `password` | `accessToken`, `refreshToken`, `userId`, `username`, `role` | 登录 |
| POST | `/api/v1/app/auth/register` | `username`, `password`, `realName`, `phone`, `idCard?`, `emergencyContactName?`, `emergencyContactPhone?` | 同登录 | 注册后直接返回 token |
| POST | `/api/v1/app/auth/refresh` | `refreshToken` | `accessToken`, `refreshToken` | **App 当前发 query，契约要求 JSON body，P4 需修 App** |
| GET | `/api/v1/app/me` | 无 | `userId`, `username`, `realName`, `phoneMasked`, `privacyScope`, `emergencyContactName`, `emergencyContactPhone` | 个人资料 |
| PUT | `/api/v1/app/me` | `emergencyContactName?`, `emergencyContactPhone?`, `privacyScope?` | 空 | 当前 App 只传 `privacyScope` |

`privacyScope` 枚举：`ADMIN` / `CONTACT` / `PUBLIC`。

### 1.2 路线与风险点

| 方法 | 路径 | 请求关键字段 | 响应 `data` 关键字段 | 说明 |
|---|---|---|---|---|
| GET | `/api/v1/app/routes` | query: `keyword?`, `difficulty?` | `RouteVO[]`：`id,name,difficulty,description,distanceM,status,line` | 只返回 ACTIVE |
| GET | `/api/v1/app/routes/{id}` | 路径 `id` | 扁平 `RouteDetailVO`：`id,name,difficulty,description,distanceM,line,riskPoints[]` | `line` 为 `[[lng,lat]]` |
| GET | `/api/v1/app/risk-points/nearby` | query: `lng`, `lat`, `radius?`, `routeId?` | `RiskPointVO[]` | App 已封装，当前页面暂未使用 |

`RiskPointVO` 关键字段：`id,routeId,type,level,lng,lat,description,validFrom,validTo,status`。

### 1.3 报备

| 方法 | 路径 | 请求关键字段 | 响应 `data` 关键字段 | 说明 |
|---|---|---|---|---|
| GET | `/api/v1/app/filings` | query: `page`, `size` | `total,page,size,list[]` | `list` 为 `FilingVO` |
| POST | `/api/v1/app/filings` | `routeId?`, `customLine?`, `planStartAt`, `planEndAt`, `companionUsernames[]`, `remark?`, `checkInIntervalMin`, `submit` | `FilingVO` | 创建草稿/直接提交 |
| GET | `/api/v1/app/filings/{id}` | 路径 `id` | `FilingVO` | 详情含回执、同行人 |
| POST | `/api/v1/app/filings/{id}/submit` | 无 | `FilingVO` | DRAFT/SUBMITTED → 生成回执；同行人未确认时停留在 SUBMITTED |
| POST | `/api/v1/app/filings/{id}/cancel` | 无 | 空 | 终态 CANCELED |
| POST | `/api/v1/app/filings/{id}/checkin` | `lng`, `lat`, `source?` | `{ nextCheckInAt }` | **App 当前发 `{}`，P4 必须补 `lng/lat/source`** |
| POST | `/api/v1/app/filings/{id}/companions/confirm` | `accept: boolean` | 当前契约返回空；建议同时返回 `FilingVO` | 同行人确认/拒绝 |
| DELETE | `/api/v1/app/filings/{id}` | 无 | `{ id }` | **契约中没有；App 已用 Mock 实现，真实后端需决定是否提供** |

`FilingVO` 关键字段：`id,userId,username,routeId,routeName,planStartAt,planEndAt,status,receiptNo,remark,checkInIntervalMin,nextCheckInAt,lastCheckInAt,companions,createdAt`。

`CompanionVO`：`userId,username,realName,status,confirmedAt`。

### 1.4 轨迹

| 方法 | 路径 | 请求关键字段 | 响应 `data` 关键字段 | 说明 |
|---|---|---|---|---|
| POST | `/api/v1/app/tracks/points` | `filingId`, `points[]` | `accepted`, `duplicated` | 批量上报，按 `clientPointId` 幂等；单批最多 200 点 |

`points[]` 每项：

```json
{
  "clientPointId": "uuid",
  "lng": 120.115,
  "lat": 30.24,
  "altitude": 32.5,
  "accuracy": 8.0,
  "capturedAt": "2026-11-14T08:30:00+08:00"
}
```

### 1.5 预警

| 方法 | 路径 | 请求关键字段 | 响应 `data` 关键字段 | 说明 |
|---|---|---|---|---|
| GET | `/api/v1/app/warnings` | query: `page?`, `size?` | `WarningVO[]` | App 当前按数组处理；契约有 page/size 参数但返回数组 |
| POST | `/api/v1/app/warnings/{id}/ack` | 无 | 空 | 已读回执 |

`WarningVO` 关键字段：`id,type,level,title,content,status,routeId,validFrom,validTo,publishedAt,acked`。

---

## 2. 新增接口（后端必须补）

### 2.1 SOS 紧急求助（P0）

| 项目 | 内容 |
|---|---|
| 方法/路径 | `POST /api/v1/app/sos` |
| 请求 | `{ filingId: number, lng: number, lat: number }` |
| 响应 | `{ id, filingId, lng, lat, sentAt, sharedTo }` |
| 规则 | 校验报备属于当前用户；记录求助事件；通知紧急联系人；建议做频率限制/幂等；`sharedTo` 返回实际通知对象名称 |
| App 现状 | 已接 `app/api/sos.uts`，Mock 成功；真实后端未提供 |

### 2.2 数据看板（P0）

| 项目 | 内容 |
|---|---|
| 方法/路径 | `GET /api/v1/app/stats` |
| 请求 | 无 |
| 响应 | `{ totalDistanceM, checkInCount, completedCount }` |
| 统计口径 | 仅当前用户；`totalDistanceM` 为已完成报备路线里程之和；`checkInCount` 为累计成功打卡次数；`completedCount` 为 `DONE` 报备数 |
| App 现状 | 已接 `app/api/stats.uts`；后端未提供时看板保持 0，不影响其他页面 |

### 2.3 同行人待确认列表（P0）

| 项目 | 内容 |
|---|---|
| 方法/路径 | `GET /api/v1/app/filings/pending-companions` |
| 请求 | query: `page?`, `size?` |
| 响应 | `[{ filingId, routeName, ownerName, planStartAt, planEndAt, status }]` |
| 用途 | 当前 App 有 `pages/companion/confirm.uvue`，但没有“待我确认”入口；后端补列表或推送深链后，才能从 App 内进入 |
| 备选 | 后端通过站内信/推送发深链 `pages/companion/confirm?id=...`，可不加列表接口 |

### 2.4 轨迹回放（P1）

| 项目 | 内容 |
|---|---|
| 方法/路径 | `GET /api/v1/app/filings/{id}/playback` |
| 请求 | 路径 `id` |
| 响应 | `PlaybackVO`：`filingId,line,startAt,endAt,pointCount` |
| 用途 | `pages/record/detail.uvue` 目前是占位说明；后端开放 App 端点后接 `TrailMap mode="replay"` |
| 现状 | OpenAPI 只有 `/api/v1/admin/tracks/{filingId}`；App 不私调 admin 接口 |

### 2.5 删除报备（P1）

| 项目 | 内容 |
|---|---|
| 方法/路径 | `DELETE /api/v1/app/filings/{id}` |
| 请求 | 路径 `id` |
| 响应 | `{ id }` |
| 规则 | 建议只允许删除 DRAFT/CANCELED；已提交/进行中应走取消，不物理删除 |
| 现状 | 契约没有；App 历史列表长按删除目前仅 Mock |

### 2.6 自定义路线（P1，二选一）

当前 App 的 `pages/route/custom.uvue` 通过 `POST /api/v1/app/routes` 创建路线，但 OpenAPI 只有 admin 的 `/admin/routes`，没有 App 端创建接口。

**方案 A（推荐，复用现有契约）**：不新增 App 路线接口；创建报备时使用 `FilingCreateRequest.customLine`：

```json
{
  "customLine": [[120.1, 30.2], [120.11, 30.21], [120.12, 30.22]],
  "planStartAt": "...",
  "planEndAt": "...",
  "checkInIntervalMin": 30,
  "submit": false
}
```

App 需要把“新建自定义路线”改成“新建报备时传 customLine”。

**方案 B**：新增 `POST /api/v1/app/routes`，请求 `{name,difficulty,distanceM,description?,line}`，响应 `RouteVO`；需要同步更新 OpenAPI。

---

## 3. 契约不一致 / App 待修（P4）

| 编号 | 问题 | 当前 App | 后端契约 | 处理建议 |
|---|---|---|---|---|
| 1 | 刷新 token 参数位置 | `POST /app/auth/refresh?refreshToken=...`，body 为空 | JSON body `{ refreshToken }` | 改 App 为 body；不要只兼容 query |
| 2 | 打卡缺坐标 | `POST .../checkin` 发 `{}` | 必填 `lng,lat`，`source` 可选 | 改 App 传当前坐标；`source` 用 `MANUAL`/`AUTO` |
| 3 | 同行人确认返回 | App 类型写 `FilingVO` | 契约只返回 `ApiResult`，无 `data` | App 只判断 `ok` 后重拉详情；或后端返回更新后的 `FilingVO` |
| 4 | 取消返回 | App 类型写 `FilingVO` | 契约返回空 | 同上，App 重拉详情 |
| 5 | 删除报备 | App 已调用 DELETE | 契约无此端点 | 后端补或 App 去掉长按删除 |
| 6 | 自定义路线 | App 调 `POST /app/routes` | 契约无 App 端创建 | 优先改用 `customLine` |
| 7 | 预警分页 | App 把 `data` 当数组 | 契约有 `page/size` 参数但 `data` 是数组 | 明确是否分页；若分页则改 App 读取 `list` |
| 8 | SOS / 统计 | 已接 Mock | 契约无 | 按本文第 2 节补 |
| 9 | 回放 | 页面占位 | 只有 admin 端点 | 新增 App 回放端点 |
| 10 | 同行人待确认入口 | 页面存在，无入口 | 无列表接口 | 补列表或推送深链 |

---

## 4. 建议联调顺序

1. **认证**：登录 → 刷新 → `/app/me`；先确认 401 续期不会再触发循环。
2. **路线**：列表 → 详情（检查 `line` 的 `[lng,lat]` 顺序、`riskPoints`）。
3. **报备**：创建草稿 → 详情 → 提交 → 同行人确认 → 状态变 FILED。
4. **打卡**：传真实坐标，确认 `nextCheckInAt` 重置。
5. **轨迹**：批量上报，重复 `clientPointId` 返回 `duplicated`。
6. **预警**：列表 → ack，刷新后 `acked=true`。
7. **SOS**：真实求助事件 + 紧急联系人通知。
8. **统计**：完成 1 条报备后看板数字变化。
9. **回放/待确认/删除**：按第 2 节补齐后再接。

---

## 5. 验收标准

- [ ] App 把 `USE_MOCK` 改为 `false`、`BASE_URL` 指向局域网后，登录/首页/报备/轨迹/预警主链路可用。
- [ ] 所有响应字段与 `docs/contracts/openapi.yaml` 一致；新增字段不破坏旧字段。
- [ ] 401 只触发一次 refresh；refresh 失败清 token 并回登录页。
- [ ] 5xx/断网/超时不会白屏，App 有统一友好 Toast。
- [ ] 打卡请求带 `lng/lat/source`。
- [ ] 同行人确认后报备状态正确推进。
- [ ] SOS 请求可追踪、可审计，且不会重复轰炸紧急联系人。
- [ ] 统计口径与看板文案一致（里程 km、打卡次数、完成数）。
- [ ] 回放接口只返回当前用户有权查看的报备轨迹。
- [ ] `DELETE` 只允许安全状态，不能删除进行中的报备。