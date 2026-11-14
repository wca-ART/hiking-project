# 徒步报备与山地安全管理系统
##稳定版本
> 软件项目总览文档（兼具《可行性分析报告》《需求规格说明书》《概要设计说明书》《详细设计说明书》《数据库设计文档》《测试报告》要点索引）

| 项目 | 内容 |
| --- | --- |
| 文档名称 | 徒步报备与山地安全管理系统 — 项目总览与文档索引 |
| 文档版本 | v0.2（骨架版，随代码同步演进） |
| 编制日期 | 2026-11-14 |
| 适用读者 | 项目组成员、指导教师/评审人、接手维护者 |
| 仓储形态 | 单仓 monorepo，7 人分工、按目录划分所有权、PR 合并 |
| 文档定位 | 本文件是整套交付文档的**入口与总纲**；逐项细节分别见 `docs/contracts/`、`docs/adr/` 及第 14 章「文档索引」 |

---

## 1 引言

### 1.1 编写目的

说明本系统的建设背景、需求边界、总体设计与关键实现，使读者在不阅读全部代码的前提下，能够判断三件事：

1. 这个系统要解决什么问题、做到什么程度；
2. 系统由哪些模块构成、模块之间如何协作、数据如何落地；
3. 当前哪些部分是**已验证可用**、哪些还是**待办**。

### 1.2 项目背景

户外徒步事故的高发环节集中在「失联」：出发无人知晓、途中无人发现、超时无人报警。传统做法依赖同行人互相看顾与事后搜救，缺少**事前报备 + 事中监测 + 事后留痕**的闭环。

本系统面向山地徒步场景，提供三段式能力：

- **行前**：出行者提交报备（计划路线、起止时间、同行人、应急联系人），管理端审核备案并生成回执；
- **行中**：App 按固定间隔上报轨迹点并定期打卡；后台定时比对「计划线」与「实际轨迹点」，超时未打卡、偏离路线、长时间静止三类异常自动生成事件并推送；
- **行后**：轨迹封存、可回放复核；全程操作留审计日志。

### 1.3 术语与缩写

| 术语 | 含义 |
| --- | --- |
| 报备 / 备案（Filing） | 一次出行计划的主体记录，含路线、时间窗、同行人、打卡间隔等 |
| 打卡（Check-in） | 行中的周期性「我还安全」信号，分自动定位打卡（`AUTO`）与手动打卡（`MANUAL`） |
| 计划线 | 报备时选定或自绘的路线折线；偏离判定以它为基准 |
| 偏离 | 实际轨迹点距计划线中心线超过阈值且满足连续性条件 |
| 异常事件（AnomalyEvent） | 判定引擎产出的问题记录，类型为超时/偏离/静止 |
| 预警（Warning） | 管理端发布给出行者的通知（天气、落石、封路等），有下发与确认状态 |
| 风险点（RiskPoint） | 沿线的固定隐患地物（落石区、涉水点、无信号区等），带有效期 |
| 回执编号 | 备案通过后生成的编号，供出行者与管理端对账 |
| WGS-84 | 系统统一坐标基准（EPSG:4326）；GCJ-02 仅在接入高德底图时转换 |
| Monorepo | 后端、管理端 Web、出行者 App、数据库脚本同处一个仓库 |

### 1.4 参考资料

**仓库内文档（随代码维护，优先级高于口头约定）**

| 文件 | 内容 |
| --- | --- |
| `docs/contracts/openapi.yaml` | 29 个接口的唯一事实来源 |
| `docs/contracts/enums.md` | 全部枚举与状态机字面量 |
| `docs/contracts/params.md` | 判定阈值冻结值 |
| `docs/contracts/coordinate.md` | 坐标基准与转换踩坑清单 |
| `docs/adr/0001`、`docs/adr/0002` | 架构决策记录（含地图选型） |
| `docs/README.md` | 文档区自身的维护规则 |

**外部规范**：软件开发文档十三种编制要求（可行性分析报告、项目开发计划、软件需求说明书、概要设计说明书、详细设计说明书、用户操作手册、测试计划、测试分析报告、开发进度月报、项目开发总结报告、软件维护手册、软件问题报告、软件修改报告）。

---

## 2 可行性分析

### 2.1 技术可行性

| 关注点 | 结论 | 依据 |
| --- | --- | --- |
| 空间计算 | 可行 | PostgreSQL + PostGIS 提供 `ST_Distance`、`ST_DWithin`、GIST 索引，偏离/就近查询无需自研空间索引 |
| 移动端定位与地图 | 有条件可行 | uni-app x 需通过 `uni-map-amap` 插件接入高德，且**必须走自定义基座**（见 ADR 0002）；这是主要工程成本 |
| 离线可用 | 部分可行 | 采用「数据离线 + 瓦片缓存」而非完整离线地图；无网时本地围栏（300 m）仍可提醒 |
| 后端业务复杂度 | 可行 | 状态机 + 定时扫描 + 空间查询，均为成熟范式；无需引入额外中间件 |
| 团队协作 | 可行 | 单仓 monorepo + 目录所有权 + 契约文档先行，适合 7 人并行 |

### 2.2 经济可行性

技术栈全部为开源软件（Java 17 / Spring Boot / PostgreSQL / PostGIS / Vue / uni-app x），无商业授权支出；开发期使用本机数据库与本地进程即可，无需云资源。仅在真机联调与云打包环节产生少量设备与打包成本。

### 2.3 运行与社会可行性

系统处理的是**位置与联系方式**这类敏感数据，因此在设计上做了三处收敛：联系方式可见范围分 `ADMIN / CONTACT / PUBLIC` 三档且默认最严格；管理端接口与 App 接口分域鉴权；关键操作写 `audit_log`。这些措施使方案在数据合规层面具备可解释性。

### 2.4 结论

技术路线成立、成本可控、数据风险有明确控制手段，**具备实施条件**。主要风险集中在移动端地图插件的基座与打包流程，已在 ADR 0002 中给出应对方案。

---

## 3 项目范围与分工

### 3.1 需求分级

| 级别 | 内容 | 当前状态 |
| --- | --- | --- |
| A 级（必须） | 账号与鉴权、路线与风险点、报备提交与审核、轨迹上报、定期打卡、超时判定、管理端看板、预警发布 | 骨架已走通 |
| B 级（应该） | 偏离判定、轨迹回放、同行人确认、应急联系人、反馈合并成点位 | 已实现主要路径 |
| C 级（可选） | 长时间静止判定、天气自动匹配与待确认预警（需求 21）、离线补传调度 | 部分未接（见第 12 章） |

### 3.2 人员分工与目录所有权

7 人：6 名模块负责人 + 1 名整合人。**每人只改自己目录**，跨目录改动发 issue 说明。

| 角色 | 职责范围 | 可改目录 |
| --- | --- | --- |
| A | 账号 / 备案 / 预警 | `backend/account-filing-warning` |
| B | 路线 / 风险点 / 轨迹 / 回放 | `backend/route-track` |
| C | 出行者 App 页面 | `app/pages` |
| D | App 组件与模块 | `app/uni_modules` |
| E | 管理端页面 | `web/src/views` |
| F | 数据库 + 异常引擎 + 地图模块 | `db`、`backend/anomaly`、`web/src/modules/geo` |
| 整合人 | 集中式文件、契约、构建与发布 | `app/pages.json`、`backend/pom.xml`、`application.yml`、`deploy/compose.yml`、`docs/contracts/**`、`.vscode/**`、`backend/common/**` |

### 3.3 协作节奏

- `main` 受保护，只能通过 PR 合入；每人长期分支 `feat/<role>`。
- 每周三、周五各交一次 PR；**没写完也要推上来**，让进度可见。
- 契约先改文档再改代码；文档与代码不一致时以文档为准并提 issue。
- 提交前必须 `bash scripts/verify.sh`（至少跑自己那部分）通过。

---

## 4 软件需求规格说明

### 4.1 角色与权限

| 角色 | 入口 | 权限要点 |
| --- | --- | --- |
| 出行者 `USER` | App | 注册登录、浏览路线与风险点、提交报备、打卡、上报轨迹、查看预警、管理个人资料与应急联系人 |
| 管理员 `ADMIN` | Web 后台 | 路线与风险点维护、报备审核、预警发布、异常处置、用户管理、数据导入、轨迹回放；**仅默认管理员可新增其他管理员** |

### 4.2 功能需求清单

| 编号 | 功能 | 说明 |
| --- | --- | --- |
| FR-01 | 注册与登录 | 用户名 4–32 位、密码至少 8 位；连续失败 5 次锁定 15 分钟 |
| FR-02 | 令牌刷新 | access token 2 小时、refresh token 7 天 |
| FR-03 | 路线浏览 | 列表 + 详情（折线、难度、爬升、里程） |
| FR-04 | 风险点查询 | 按当前位置就近查询，默认半径 1000 m，含类型与等级 |
| FR-05 | 提交报备 | 选路线或自绘、填时间窗、同行人、应急联系人、打卡间隔（15–120 分钟） |
| FR-06 | 同行人确认 | 待确认/已确认/已拒绝；全部确认后自动进入待审核 |
| FR-07 | 备案审核 | 管理端通过生成回执编号并进入推送名单；驳回退回草稿并可修改重提 |
| FR-08 | 定期打卡 | 默认 30 分钟一次；宽限 15 分钟；再 30 分钟升级通知本人与应急联系人 |
| FR-09 | 轨迹上报 | 标准档 60 s / 省电档 300 s 采集；每 20 点或 5 分钟批量上传 |
| FR-10 | 偏离判定 | 超 200 m 且连续 3 点或持续 10 分钟；精度差于 100 m 的点不参与 |
| FR-11 | 静止判定 | 连续 60 分钟位移小于 100 m（C 级） |
| FR-12 | 异常处置 | 管理端查看待处置事件、标记处置、关闭 |
| FR-13 | 预警发布 | 管理端发布/撤回/更正，出行者可见并可确认已读 |
| FR-14 | 轨迹回放 | 管理端按报备查看轨迹，回放前按 RDP 抽稀（容差 5 m） |
| FR-15 | 用户反馈 | App 上报点位问题，管理端审核后合并为正式风险点 |
| FR-16 | 数据导入 | 管理端批量导入路线与风险点 |
| FR-17 | 审计日志 | 关键操作留痕，供追溯 |

### 4.3 非功能需求

| 类别 | 要求 |
| --- | --- |
| 数据安全 | 密码以 BCrypt 存储；联系方式按 `PrivacyScope` 分级可见；敏感字段加密密钥由环境变量注入 |
| 传输与鉴权 | 全部接口走 JWT；App 域与管理域鉴权分离 |
| 一致性 | 备案状态非法流转一律返回 **409**，不静默纠正 |
| 可维护性 | 表结构只由 Flyway 管理，`ddl-auto` 恒为 `none`；业务阈值集中在 `Constants.java` |
| 兼容性 | 后端 JDK 17；管理端现代浏览器；App 端 Android（uni-app x 自定义基座） |

### 4.4 运行环境

| 组件 | 版本要求 |
| --- | --- |
| JDK | 17 |
| PostgreSQL / PostGIS | 18.x / 3.6（需 `postgis`、`btree_gist`、`pgcrypto` 扩展） |
| Node.js | 18+（管理端构建） |
| HBuilderX | 用于 App 真机运行与打包 |
| Docker Desktop | 仅全栈一键部署需要 |

---

## 5 概要设计与体系结构

### 5.1 总体架构

```
┌──────────────┐        HTTPS/JSON        ┌──────────────────────────┐
│ 出行者 App    │ ───────────────────────▶ │                          │
│ uni-app x    │ ◀─────────────────────── │   Spring Boot 3 后端      │
│ .uvue/.uts   │                          │   /api/v1/app/**          │
└──────────────┘                          │   /api/v1/admin/**        │
                                          │                          │
┌──────────────┐        /api 反代          │  定时任务：异常判定扫描    │
│ 管理端 Web    │ ───────────────────────▶ │                          │
│ Vue 3 + EP   │ ◀─────────────────────── │                          │
└──────────────┘                          └────────────┬─────────────┘
                                                       │ JPA / JDBC
                                                       ▼
                                          ┌──────────────────────────┐
                                          │ PostgreSQL + PostGIS     │
                                          │ geometry(4326) + GIST    │
                                          └──────────────────────────┘
```

两类客户端（App 与 Web）共享同一后端与同一套契约文档；数据库是唯一的持久化事实来源。

### 5.2 技术选型

| 层次 | 选型 | 理由 |
| --- | --- | --- |
| 后端框架 | Spring Boot 3.2.5 + Spring Data JPA | 生态成熟，事务与校验开箱可用 |
| 数据库 | PostgreSQL 18 + PostGIS 3.6 | 空间查询与索引原生支持，避免自研几何计算 |
| 迁移 | Flyway 9.22.3 | 版本化 SQL，配合号段避免多人冲突 |
| 管理端 | Vue 3.5 + Element Plus 2.8 + Pinia + Vue Router + Vite 5 + TypeScript | 组件齐全，适合后台表格与表单密集场景 |
| 出行者端 | uni-app x（`.uvue` / `.uts`） | 一套代码出 Android App，支持原生定位 |
| 地图 | 高德（App 插件 + Web JS API） | 国内底图与坐标系适配完善，决策见 ADR 0002 |
| 部署 | Docker Compose + Nginx | 单机可复现，反向代理统一入口 |

### 5.3 模块划分

```
backend/                       Java 17 + Spring Boot 3，Maven 多模块
├── common/                    统一返回体、异常、审计切面、常量、字段加密（跨模块共享）
├── account-filing-warning/    A：账号 / 备案 / 预警（包 com.hiking.afw）
├── route-track/               B：路线 / 风险点 / 轨迹 / 回放（com.hiking.rt）
├── anomaly/                   F：异常引擎与定时扫描（com.hiking.anomaly）
└── boot/                      启动模块：主类 + application.yml（唯一可执行产物）
db/migration/                  Flyway 脚本：V0001 基线，V0xx/V1xx/V2xx/V3xx 各人号段
db/seed/                       开发种子数据（3 条杭州路线 + 5 个风险点）
web/                           管理端：views 归 E，modules/geo 归 F
app/                           出行者 App：pages/ 归 C，uni_modules/ 归 D
deploy/                        compose、nginx、备份脚本、内网穿透说明
docs/contracts/                接口与枚举契约（整合人维护，改动走 PR）
docs/adr/                      架构决策记录
scripts/                       verify.sh（自检）、smoke.sh（接口冒烟）、local-pg.sh、build-apk.md
```

### 5.4 依赖规则

1. 业务模块依赖 `common`，**模块之间不互相依赖**；需要跨模块读数据时走 service 接口由 `boot` 装配，或直接查表视图，禁止反向引用实体。
2. 只有 `boot` 产出可执行 jar；其余模块打成普通 jar。
3. 前端不直连数据库、不硬编码枚举中文，一律用字典映射。

### 5.5 部署视图

| 方式 | 组成 | 适用 |
| --- | --- | --- |
| 全栈一键 | `deploy/docker-compose`：postgres + backend + nginx | 演示与验收 |
| 本地开发 | 本机 PostgreSQL(5433) + jar(8080) + Vite(5173) | 日常联调 |
| App | HBuilderX 自定义基座 + 局域网 IP | 真机验证 |

---

## 6 详细设计要点

### 6.1 备案状态机

```
DRAFT     -> SUBMITTED, AUDITING, CANCELED
SUBMITTED -> AUDITING, FILED, DRAFT, CANCELED
AUDITING  -> FILED, DRAFT, CANCELED
FILED     -> ONGOING, CANCELED
ONGOING   -> DONE, CANCELED
DONE      -> (终态)
CANCELED  -> (终态)
```

关键规则：

- 提交时**无待确认同行人** → 直接 `AUDITING`；**有同行人** → `SUBMITTED`，全部确认后自动进 `AUDITING`。
- `AUDITING` 不进推送名单、不能上报轨迹、不能开始行程。
- 管理端通过 → `FILED`（生成回执编号、开始计时打卡、进入推送名单）；驳回需带 `reason`，退回 `DRAFT`。
- 非法流转统一 **409**，并在 `filing_change_log` 留痕。

### 6.2 异常判定算法

三类判定共用一个扫描任务，逐条遍历处于 `FILED` / `ONGOING` 的报备：

| 类型 | 判定条件 | 输出 |
| --- | --- | --- |
| `TIMEOUT` | 当前时间 > 计划打卡时间 + 15 min 且无打卡记录 | 提醒本人；再 30 min 无响应 → 升级 |
| `DEVIATION` | 轨迹点到计划线距离 > 200 m，且连续 3 点 或 持续 10 min | 生成偏离事件 |
| `STILL` | 连续 60 min 的轨迹点位移 < 100 m | 生成静止事件 |

抗噪处理：`accuracy > 100 m` 的点直接剔除，不参与任何距离判定（避免 GPS 漂移误报）。

### 6.3 回放抽稀

回放请求先按时间排序取点，再用 RDP 算法以 5 m 容差抽稀，减少传输量；抽稀只影响传输与绘制，不改动入库数据。

### 6.4 坐标处理

- 库、接口、地图展示统一 **WGS-84**，经纬度顺序一律 `lng` 在前。
- 仅需实现 **GCJ-02 → WGS-84** 单向转换（高德返回的坐标入库前转换）。
- 空间字段写 `geometry(..., 4326)`，近邻查询用 `ST_DWithin` 而非手工算距离。

### 6.5 App 端采集与离线

- 采集间隔随电量自适应：低于 20% 切省电档（300 s）。
- 轨迹点先入本地队列，攒够 20 点或满 5 分钟批量上传。
- 无网时启用本地围栏（半径 300 m）做本地提醒；恢复网络后补传队列。

### 6.6 关键链路时序（报备 → 预警）

1. App 创建报备（`POST /api/v1/app/filings`）→ 返回 `DRAFT`；
2. 提交（`POST /api/v1/app/filings/{id}/submit`）→ 按同行人情况进 `SUBMITTED` 或 `AUDITING`；
3. 管理端审核通过（`POST /api/v1/admin/filings/{id}/approve`）→ `FILED`，回执编号写入响应；
4. 行中 App 打卡与批量上报轨迹；
5. 扫描任务判定异常 → 写 `anomaly_event` 与管理端待办；
6. 管理端处置或发布预警 → `notification` 下发，App 读取并可确认。

---

## 7 数据库设计

### 7.1 设计原则

- 表名小写下划线；状态与类型字段存 `enums.md` 中的**大写英文码**；时间统一 `TIMESTAMPTZ`。
- 主键 `BIGSERIAL`；通用 `updated_at` 由 `set_updated_at()` 触发器维护。
- 空间数据一律 `geometry(..., 4326)` 并建 GIST 索引。
- `track_point` 初期不分区，数据量上来后按 `captured_at` 月分区（另起迁移，由 F 负责）。

### 7.2 表清单（17 张）

| 分组 | 表 | 用途 |
| --- | --- | --- |
| 账号 | `app_user` | 用户与角色、密码哈希、联系方式可见范围 |
| 账号 | `emergency_contact` | 应急联系人（超时会通知到人） |
| 路线 | `route` | 路线主体，含 `geom LineString`、难度、里程、爬升 |
| 路线 | `risk_point` | 风险点位，`geom Point`、类型、等级、有效期、来源 |
| 路线 | `feedback` | 用户反馈，审核后合并为正式点位 |
| 报备 | `filing` | 报备主体，含计划线 `custom_geom`、时间窗、打卡间隔、状态 |
| 报备 | `companion` | 同行人与确认状态 |
| 报备 | `filing_change_log` | 状态与关键字段变更留痕 |
| 轨迹 | `track` | 一次出行的轨迹封存（`geom LineString`） |
| 轨迹 | `track_point` | 原始轨迹点（`geom Point`、精度、采集时间、来源） |
| 打卡 | `check_in` | 打卡记录（自动/手动、时间、位置） |
| 异常 | `anomaly_event` | 超时/偏离/静止事件，含等级与处置状态 |
| 预警 | `warning` | 预警主体，含级别与发布状态 |
| 预警 | `warning_hit` | 预警下发命中记录与确认状态 |
| 预警 | `notification` | 站内通知 |
| 预警 | `weather_alert_raw` | 天气原始告警（供后续自动匹配使用） |
| 审计 | `audit_log` | 关键操作审计 |

### 7.3 迁移与号段

| 脚本 | 内容 |
| --- | --- |
| `V0001__baseline.sql` | 基线：11 张业务表 + 扩展（postgis / btree_gist / pgcrypto）+ 索引 + 触发器 |
| `V1001__afw_init.sql` | A 号段起点 |
| `V2001__rt_init.sql` | B 号段起点（含 `feedback`） |
| `V3001__anomaly_init.sql` | F 号段起点 |
| `V4001__feature_pack.sql` | 功能包：`emergency_contact`、`check_in`、`filing_change_log`、`notification`、`weather_alert_raw` + 补齐列与索引（全部 `if not exists`，可重复执行） |

号段约定：A=`V1xxx`，B=`V2xxx`，F=`V3xxx`，整合人跨模块=`V4xxx` 及以上。

### 7.4 种子数据

`db/seed/dev_seed.sql` 提供 3 条真实杭州路线（西湖群山人字线、午潮山北坡线、九龙山脊环线）与 5 个风险点位（落石 / 山洪 / 无信号 / 陡坡 / 野生动物），用于本地联调与冒烟；仅在开发库导入，不进生产。

---

## 8 接口设计

### 8.1 约定

- 前缀分域：App `/api/v1/app/**`，管理端 `/api/v1/admin/**`，互不复用。
- 统一返回体 `{ code, message, data }`；分页参数默认 20 条、上限 100 条。
- 鉴权用 `Authorization: Bearer <token>`；App 域与管理域令牌不通用。
- 契约文件 `docs/contracts/openapi.yaml` 目前登记 **29 个路径**；后端实际已实现 **77 个接口方法**（App 域 36 / 管理域 41）。两者存在滞后，属已知问题 **ISS-07**，以「先改文档再改代码」为收敛方向。

### 8.2 App 端接口（36 个方法，按分组）

| 分组 | 主要端点 |
| --- | --- |
| 认证与资料 | `/app/auth/register`、`/app/auth/login`、`/app/auth/refresh`、`GET \| PUT /app/me`、`/app/me/password`、`/app/me/username`、`/app/me/phone`、`/app/me/realname`、`/app/me/cancel` |
| 路线与风险点 | `/app/routes`、`/app/routes/{id}`、`/app/risk-points/nearby` |
| 报备 | `/app/filings`、`/app/filings/{id}`、`/app/filings/{id}/submit`、`/cancel`、`/finish`、`/clone`、`/checkin`、`/checkins`、`/changelog`、`/companions/confirm`、`/app/filings/invitations` |
| 轨迹 | `/app/tracks/points`（批量上报）、`/app/tracks/{filingId}/playback`（回放） |
| 预警与通知 | `/app/warnings`、`/app/warnings/{id}/ack`、`/app/notifications/unread-count`、`/app/notifications/{id}/read`、`/app/notifications/read-all` |
| 反馈 | `POST \| GET /app/feedback` |

### 8.3 管理端接口（41 个方法，按分组）

| 分组 | 主要端点 |
| --- | --- |
| 认证 | `/admin/auth/login`、`/admin/auth/password` |
| 路线与风险点 | `/admin/routes`、`/admin/routes/{id}`、`/admin/risk-points`、`/admin/risk-points/{id}`、`POST /admin/import/routes`、`/admin/import/risk-points` |
| 报备审核 | `/admin/filings`、`/admin/filings/{id}`、`/filings/{id}/approve`、`/reject`、`/finish`、`/cancel`、`/checkins`、`/changelog` |
| 回放 | `/admin/tracks/{filingId}`（抽稀后返回） |
| 预警 | `/admin/warnings`、`/warnings/{id}/retract`、`/correct`、`/confirm`、`/stats`、`/admin/warnings/stats` |
| 天气 | `/admin/weather/pending`、`/admin/weather/ingest` |
| 异常 | `/admin/anomalies`、`/admin/anomalies/{id}`、`/admin/anomalies/summary`、`/admin/anomalies/{id}/dispose` |
| 用户 | `/admin/users/{id}`、`/admin/app-users/{id}` |
| 反馈 | `/admin/feedback`、`/admin/feedback/{id}/review` |

### 8.4 错误约定

| HTTP | 场景 |
| --- | --- |
| 400 | 参数校验失败 |
| 401 | 未登录或令牌过期 |
| 403 | 角色不足（如非默认管理员新增管理员） |
| 404 | 资源不存在 |
| 409 | 状态机非法流转、用户名重复 |

---

## 9 用户界面设计

### 9.1 管理端页面（11）

`Login`、`UserManage`、`AppUserList`、`RouteList`、`RiskPointList`、`ImportData`、`FilingList`、`FilingDetail`、`WarningPublish`、`AnomalyList`、`FeedbackReview`

布局：统一外壳由 `web/src/layout/AppLayout.vue` 承载；列表页统一「筛选 + 表格 + 分页」，详情页按分区承载主信息、同行人、轨迹回放与操作按钮。通用组件在 `web/src/components/`：`AmapKeyDialog`（地图 Key 配置）、`AmapLineEditor`（点划建线）、`AmapPointPicker`（点位拾取）、`RouteLinePreview`（折线预览）、`AppUserDrawer`（用户详情抽屉）。

### 9.2 出行者 App 页面（17）

| 分组 | 页面 |
| --- | --- |
| 入口 | `index/index`、`login/login`、`register/register` |
| 路线 | `route/detail`、`route/map`、`route/custom` |
| 报备 | `filing/create`、`filing/detail`、`filing/history` |
| 行中 | `record/detail`、`track/live`、`companion/confirm` |
| 预警 | `warning/list` |
| 我的 | `me/profile`、`me/contacts`、`me/notifications`、`me/about` |

交互约定：报备创建按「选路线 → 定时间 → 加同行人 → 设打卡间隔 → 提交」线性推进；行中页常驻打卡按钮与实时位置；无网时给出明确的「已离线缓存」提示，不静默失败。

---

## 10 部署与运行手册

### 10.1 Windows 双击就走（本机最省事）

| 文件 | 作用 |
| --- | --- |
| `start-all.bat` | 依次起 数据库(5433) → 后端(8080) → 前端(5173)，各步等端口真就绪，最后自动开浏览器 |
| `stop-all.bat` | 按端口结束 8080/5173 的进程树，再 `local-pg.sh stop` 关库 |

细节：会先检查 Git Bash / JDK / jar / `web/node_modules`（缺依赖自动 `npm install`）；端口已在监听就跳过（可重复双击）；后端启动时自动带上 `DB_URL=jdbc:postgresql://localhost:5433/hiking`、`DB_USER/DB_PASSWORD=hiking`；数据库步骤输出写进 `%TEMP%\hiking-local-pg.log`（避免终端编码串码）。两个新开的黑窗口即后端/前端日志，关掉即停。

### 10.2 全栈一键（需 Docker Desktop）

```bash
cd deploy
cp .env.example .env          # 改 DB_PASSWORD / JWT_SECRET / FIELD_KEY
docker compose up -d --build
docker compose ps             # 等 postgres、backend 变成 healthy
```

首次启动 Flyway 自动建表，库中无 ADMIN 时创建 `admin / Admin@123456`。导入开发数据（可选）：

```bash
docker compose exec -T postgres psql -U hiking -d hiking -f /seed/dev_seed.sql
```

打开 `http://localhost` 为管理端，接口在 `http://localhost/api/v1/...`。

### 10.3 只跑后端（没有 Docker：本机 PostgreSQL + PostGIS）

```bash
# 1) 下载 PostGIS bundle（Windows x64）并解压
#    https://download.osgeo.org/postgis/windows/pg18/postgis-bundle-pg18-3.6.2x64.zip
#    单连接约 20KB/s，建议 8 路 curl -r 分段并发再拼

# 2) 首次初始化：复制本机 PG 的 bin/lib/share → ~/pgsql18，装 PostGIS，initdb，建库
bash scripts/local-pg.sh init /tmp/pgisx/postgis-bundle-pg18-3.6.2x64

# 3) 起库（127.0.0.1:5433），导入开发数据
bash scripts/local-pg.sh start
bash scripts/local-pg.sh psql -f db/seed/dev_seed.sql

# 4) 起后端（Flyway 自动建表 + 首次创建 admin / Admin@123456）
cd backend && mvn -DskipTests package && cd ..
DB_URL='jdbc:postgresql://127.0.0.1:5433/hiking' DB_USER=hiking DB_PASSWORD=hiking \
  java -jar backend/boot/target/hiking-backend.jar
```

`scripts/local-pg.sh` 支持 `init / start / stop / status / psql`，端口与路径可用 `PGPORT`、`PGHOME`、`PG_SOURCE` 覆盖。装完用 `select postgis_version();` 验证，返回 `3.x USE_GEOS=1 USE_PROJ=1` 即可。

### 10.4 只跑管理端

```bash
cd web
npm install
npm run dev        # http://localhost:5173，/api 反代到 localhost:8080
```

### 10.5 App

用 HBuilderX 打开 `app/` 目录（VS Code 改代码，HBuilderX 真机运行）。`app/api/env.uts` 的 `BASE_URL` 改成电脑局域网 IP，手机与电脑同网段。打包完整步骤见 `scripts/build-apk.md`。

### 10.6 备份与内网穿透

`deploy/` 提供数据库备份脚本与内网穿透说明，用于非公网环境下的联调演示。

---

## 11 测试与验证

### 11.1 提交门禁自检

```bash
bash scripts/verify.sh [backend|web|app|all]
```

后端编译打包 → 管理端构建 → App 结构检查，任一步失败即返回非 0，CI 与本地跑同一条。脚本内置中文路径绕行（自动建立 ASCII 目录联接后以 `-f` 打包）。

### 11.2 接口冒烟（后端起来后）

```bash
bash scripts/smoke.sh http://localhost:8080
```

8 个步骤覆盖 11 项断言：健康检查 → 管理员登录 → 路线列表 → 注册出行者 → 创建报备并提交 → 打卡 → 上报两点轨迹 → 发布预警并验证出行者可见 → 管理端回放。冒烟即最小可用性回归用例集。

### 11.3 已执行的验证结论（v0.1 记录）

| 项 | 结论 |
| --- | --- |
| 后端打包 | `mvn package` 通过，产出 `backend/boot/target/hiking-backend.jar` |
| 真库运行 | 本机 PostgreSQL 18.6 + PostGIS 3.6 上跑通，Flyway 脚本全部应用（v0.1 时为四个脚本；后续追加的 `V4001` 功能包在后端下次启动时由 Flyway 自动应用） |
| 接口冒烟 | `scripts/smoke.sh` 11 项全绿 |
| 管理端 | `npm run build` 通过；`npm run dev` 后 `/api` 反代可用（管理员登录验证过） |
| App | 17 个页面与 trail-core 模块已写、结构检查通过；真机运行需 HBuilderX |
| 部署 | compose 配置已就绪，**未在本机实际启动**（本机无 Docker） |

---

## 12 已知问题与待办（问题报告雏形）

| 编号 | 问题/待办 | 影响 | 计划 |
| --- | --- | --- | --- |
| ISS-01 | compose 一键栈未在本机验证 | 部署路径存在未验证段 | 有 Docker 的机器补 `up -d --build` + `smoke.sh` |
| ISS-02 | 系统那份 PostgreSQL 未装 PostGIS | 无法直接用系统库 | 需管理员权限按第 10.3 节步骤安装 |
| ISS-03 | App 离线队列已实现，联网补传调度器未接 | 无网期间数据滞留本地 | 由 D 补齐调度与重试退避 |
| ISS-04 | App 端轨迹回放接口未开放 | 出行者看不到自己的历史轨迹 | 待开放只读回放接口 |
| ISS-05 | 天气 API 定时匹配与待确认预警未接入（需求 21） | 预警目前只能人工发布 | 接 `weather_alert_raw` 与 `PENDING_CONFIRM` 流程 |
| ISS-06 | Flyway 9.22.3 对 PostgreSQL 18 打「未测试过」警告 | 仅日志噪音，迁移正常 | 升级 Boot 3.3+（Flyway 10）后消除 |
| ISS-07 | `openapi.yaml` 仅登记 29 个路径，后端已实现 77 个接口方法 | 前后端联调缺少契约依据，易产生字段分歧 | 按模块分批回写契约，新增接口同步登记 |

---

## 13 编码与提交约定

- 坐标：库、接口、地图统一 **WGS-84**，`lng` 在前；只做 GCJ-02 → WGS-84。
- 阈值：数值一律来自 `docs/contracts/params.md`，代码侧集中在 `backend/common/src/main/java/com/hiking/common/Constants.java`，禁止魔法数字。
- 枚举：前后端只引用 `docs/contracts/enums.md` 的字面量，中文只由前端映射。
- 表结构只由 Flyway 管，`ddl-auto` 永远 `none`。
- 中文正文不要放进 curl 命令行参数（Windows 下会按 ANSI 代码页转换），一律走 stdin。

---

## 14 文档索引

本仓库的 README 承担「总纲」，逐项交付文档按下表对号入座（规范来源：软件开发文档十三种编制要求）。

| 规范文档类别 | 本项目落点 | 状态 |
| --- | --- | --- |
| 可行性分析报告 | 第 2 章 | 已成文 |
| 项目开发计划 | 第 3 章 | 已成文（进度以 PR 记录为准） |
| 软件需求说明书 | 第 4 章 | 已成文，细节见 `docs/contracts/` |
| 概要设计说明书 | 第 5 章 | 已成文 |
| 体系结构设计说明书 | 5.1 / 5.4 / 5.5 | 已成文 |
| 详细设计说明书 | 第 6 章 | 已成文（算法与状态机） |
| 数据库设计文档 | 第 7 章 + `db/migration/` | 已成文 |
| 用户操作手册 | 第 9 章 + 第 10 章 | 骨架成文，待补截图 |
| 测试计划 / 测试分析报告 | 第 11 章 | 冒烟用例与结论成文 |
| 测试用例文档 | 11.2 冒烟步骤 | 最小用例集，待扩充表格化用例 |
| 软件问题报告 | 第 12 章 | 已成文 |
| 软件维护手册 | 第 10 章 + 附录 A | 已成文 |
| 开发进度月报 / 项目总结 / 修改报告 | 待补 | 未成文 |

---

## 附录 A 已修掉的坑（别再踩）

- **Flyway 脚本路径**：`backend/boot/pom.xml` 用 `<resources>` 把 `../../db/migration/*.sql` 打进 `classpath:db/migration`；写成 `../db/migration` 会解析到不存在的 `backend/db/migration`，日志是 `No migrations found`，接着 `AdminInitializer` 报 `关系 "app_user" 不存在`。
- **PG 的 `::` 转型**：Spring Data 的 `@Query` 会把 `x::geography` 吃成命名参数，生成 `rp.geom:geography` → `syntax error at or near ":"`。一律写 `cast(x as geography)`。
- **可空参数类型推断**：JPQL 里 `(:keyword is null or col like ...)` 会让 Hibernate 按 bytea 绑参，PG 报 `operator does not exist: character varying ~~ bytea`；加 cast 又变成 `could not determine data type of parameter $5`。动态检索改用 Criteria（`FilingSpecifications`）。
- **冒烟脚本的中文**：Windows 下 `curl.exe` 命令行参数按 ANSI 代码页转换，`-d '{"realName":"冒烟测试"}'` 会发出 GBK 字节，后端报 `Invalid UTF-8 middle byte 0xcc`。正文一律走 stdin（`--data-binary @-`）。
- **打包时 jar 被占用**：后端还在跑的话 `repackage` 报 `Unable to rename ... .jar.original`，先停进程再打包。
- **中文路径下的 Maven**：`mvn` 在含中文的目录里会把 cwd 解成乱码导致 `no POM in this directory`，用 `mvn -f C:/hiking-build/backend/pom.xml`（ASCII 目录联接）绕过，`scripts/verify.sh` 已自动化这一步。

## 附录 B 关键参数速查

| 参数 | 值 |
| --- | --- |
| 打卡间隔 / 宽限 / 升级 | 30 / 15 / 30 分钟 |
| 偏离距离 / 连续点 / 持续时长 | 200 m / 3 点 / 10 分钟 |
| 静止判定 | 60 分钟、位移 < 100 m |
| 精度剔除阈值 | 100 m |
| 采集间隔（标准/省电） | 60 s / 300 s |
| 低电切换阈值 | 20% |
| 批量上传 | 20 点或 5 分钟 |
| 离线围栏半径 | 300 m |
| 回放抽稀容差 | 5 m |
| 就近查询默认半径 | 1000 m |
| 点位默认有效期 | 30 天 |
| 令牌有效期 | 2 小时 / 刷新 7 天 |
| 密码最短长度 | 8 位 |
| 登录失败锁定 | 5 次 / 15 分钟 |
| 分页 | 默认 20，上限 100 |
