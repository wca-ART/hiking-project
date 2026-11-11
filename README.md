# 徒步报备与山地安全管理系统

出行者 App 报备行程、后台定时比对轨迹与计划线、超时/偏离/静止自动报警、管理端看板与预警推送。
7 人分工的单仓 monorepo：一人一块目录，PR 合并，集中式文件只由整合人改。

## 现在能跑到什么程度（v0.1 走通骨架）

| 部分 | 状态 |
| --- | --- |
| 后端（Spring Boot 3.2.5 + JPA + Flyway） | 编译打包通过；**已在本机真跑通**（PostgreSQL 18.6 + PostGIS 3.6，Flyway 四个脚本全应用），`scripts/smoke.sh` 11 项全绿 |
| 数据库迁移（11 张表 + PostGIS 索引） | `V0001` 基线 + `V1001/V2001/V3001` 三个号段起点，已在真库执行成功 |
| 管理端 Web（Vue 3 + Element Plus） | `npm run build` 通过，`npm run dev` 起来后 `/api` 能反代到后端（已用管理员登录验证） |
| 出行者 App（uni-app x） | 11 个页面 + trail-core 模块已写，结构检查通过；**真机运行需 HBuilderX** |
| 部署（compose + nginx + 备份） | 配置已写，未在本机跑过（本机没装 Docker） |

一条命令自检：`bash scripts/verify.sh all`（后端打包 → Web 构建 → App 结构检查）。

## 目录导览

```
backend/                       Java 17 + Spring Boot 3，Maven 多模块
├── common/                    统一返回体、异常、审计切面、常量、字段加密（跨域共享）
├── account-filing-warning/    A：账号 / 备案 / 预警（包 com.hiking.afw）
├── route-track/               B：路线 / 风险点 / 轨迹 / 回放（com.hiking.rt）
├── anomaly/                   F：异常引擎与定时扫描（com.hiking.anomaly）
└── boot/                      启动模块：主类 + application.yml（唯一可执行产物）
db/migration/                  Flyway 脚本：V0001 基线，V0xx/V1xx/V2xx/V3xx 各人号段
db/seed/                       开发种子数据（3 条真实杭州路线 + 5 个风险点）
web/                           管理端：views 归 E，modules/geo 归 F
app/                           出行者 App：pages/ 归 C，uni_modules/ 归 D
deploy/                        compose、nginx、备份脚本、Tailscale 说明
docs/contracts/                接口与枚举契约（整合人维护，改动走 PR）
docs/adr/                      架构决策记录
scripts/                       verify.sh（自检）、smoke.sh（接口冒烟）、build-apk.md
```

## 本地启动

### 0. Windows 双击就走（本机最省事）

仓库根目录两个批处理：

| 文件 | 作用 |
| --- | --- |
| `start-all.bat` | 依次起 数据库(5433) → 后端(8080) → 前端(5173)，各步等端口真就绪，最后自动开浏览器 |
| `stop-all.bat` | 按端口结束 8080/5173 的进程树，再 `local-pg.sh stop` 关库 |

细节：会先检查 Git Bash / JDK / jar / `web/node_modules`（缺依赖自动 `npm install`）；
端口已在监听就跳过（可重复双击）；后端启动时自动带上本机库的环境变量
`DB_URL=jdbc:postgresql://localhost:5433/hiking`、`DB_USER/DB_PASSWORD=hiking`；
数据库步骤的 bash 输出写进 `%TEMP%\hiking-local-pg.log`（避免终端编码串码）。
两个新开的黑窗口就是后端/前端日志，关掉即停。

> 只有用 compose 那套时才需要改 `DB_URL`；本机脚本默认指向 5433 的本地集群。

### 1. 全栈一键（推荐，需要 Docker Desktop）

```bash
cd deploy
cp .env.example .env          # 改 DB_PASSWORD / JWT_SECRET / FIELD_KEY
docker compose up -d --build
docker compose ps             # 等 postgres、backend 变成 healthy
```

首次启动 Flyway 自动建表，并在库里没有 ADMIN 时创建管理员 `admin / Admin@123456`。

导入开发数据（可选，提供 3 条路线用于报备）：

```bash
docker compose exec -T postgres psql -U hiking -d hiking -f /seed/dev_seed.sql
```

打开 `http://localhost` 就是管理端，接口在 `http://localhost/api/v1/...`。

### 2. 只跑后端（没有 Docker 时的做法：本机 PostgreSQL + PostGIS）

先把一个带 PostGIS 的 PostgreSQL 装到用户目录（**不动系统里那一份**），再起后端：

```bash
# 1) 下载对应大版本的 PostGIS bundle（Windows x64）并解压
#    https://download.osgeo.org/postgis/windows/pg18/postgis-bundle-pg18-3.6.2x64.zip
#    单连接只有 ~20KB/s，建议 8 路 curl -r 分段并发再拼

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

`scripts/local-pg.sh` 支持 `init / start / stop / status / psql`，端口和路径可用
`PGPORT`、`PGHOME`、`PG_SOURCE` 覆盖。

想直接把 PostGIS 装进系统那份 PostgreSQL（`D:\postgresql`）：

```powershell
# 必须管理员 PowerShell；把 <解压目录> 换成 bundle 路径
# 拷 lib\*.dll、bin 里缺的 DLL、share\extension\postgis*、share\contrib\postgis-3.6
# 然后：psql -U postgres -d hiking -c "create extension postgis"
```

装完用 `select postgis_version();` 验证，能返回 `3.x USE_GEOS=1 USE_PROJ=1` 即可。

### 3. 只跑管理端

```bash
cd web
npm install
npm run dev        # http://localhost:5173，/api 反代到 localhost:8080
```

### 4. App

用 HBuilderX 打开 `app/` 目录（VS Code 里改代码，HBuilderX 里真机运行）。
`app/api/env.uts` 里的 `BASE_URL` 改成电脑的局域网 IP，手机与电脑同一网段。
打包 APK 的完整步骤见 `scripts/build-apk.md`。

## 接口冒烟

后端起来后：

```bash
bash scripts/smoke.sh http://localhost:8080
```

覆盖：健康检查 → 管理员登录 → 读路线 → 注册出行者 → 建报备并提交 → 打卡 → 上报两点轨迹 → 发布预警并验证出行者可见 → 管理端回放。

## 分支与协作

- `main` 受保护，只能通过 PR 合入；每人长期分支 `feat/<role>`。
- 每周三、周五各交一次 PR；没写完的也要推上来，让进度可见。
- 只能改自己目录：A=`backend/account-filing-warning`，B=`backend/route-track`，C=`app/pages`，D=`app/uni_modules`，E=`web/src/views`，F=`db` + `backend/anomaly` + `web/src/modules/geo`。
- 集中式文件（`app/pages.json`、后端父 `pom.xml`、`application.yml`、`deploy/compose.yml`、`docs/contracts/**`、`.vscode/**`、`backend/common/**`）由整合人维护，需要改就发 issue 说明。
- 提交前必须 `bash scripts/verify.sh`（至少跑自己那部分）通过。

## 关键约定

- 坐标：库里、接口里、地图上统一 **WGS-84**，只有 GCJ-02 → WGS-84 的转换需要实现；经纬度顺序一律 `lng` 在前。
- 判定：打卡 30 分钟一次、宽限 15 分钟、再 30 分钟升级；偏离 200 米且连续 3 点或 10 分钟；静止 60 分钟位移 < 100 米；精度差于 100 米的点不参与判定。完整参数在 `docs/contracts/params.md`，后端常量对应 `backend/common/src/main/java/com/hiking/common/Constants.java`。
- 备案状态机：`DRAFT → SUBMITTED → FILED → ONGOING → DONE`，非法流转一律 409。
- 表结构只由 Flyway 管，`ddl-auto` 永远是 `none`。

## 已知待办

- compose 一键栈还没在本机跑过（本机没装 Docker Desktop）；有 Docker 的机器上补一次 `docker compose up -d --build` + `smoke.sh`。
- 想用系统那份 PostgreSQL（`D:\postgresql`）跑，需要管理员权限把 PostGIS 装进去（步骤见上）；目前验证用的是 `~/pgsql18` 的独立集群（5433）。
- App 端离线队列已写（`trail-core/utssdk/db.uts`），但联网后自动补传的调度器还没接。
- App 端轨迹回放接口未开放（目前只有 `/api/v1/admin/tracks/{filingId}`）。
- 天气 API 定时匹配 + 待确认预警（需求 21）未接入，预警目前由管理员手工发布。
- Flyway 9.22.3 对 PostgreSQL 18 会打一条「未测试过」的警告（`PostgreSQL 18.6 is newer than this version of Flyway`），能正常迁移；将来升级到 Boot 3.3+（Flyway 10）即可消除。

## 本地跑出来的坑（都已在代码里修掉，别再踩）

- **Flyway 脚本路径**：`backend/boot/pom.xml` 用 `<resources>` 把 `../../db/migration/*.sql` 打进 `classpath:db/migration`；写成 `../db/migration` 会解析到 `backend/db/migration`（不存在），日志是 `No migrations found`，接着 `AdminInitializer` 报 `关系 "app_user" 不存在`。
- **PG 的 `::` 转型**：Spring Data 的 `@Query` 会把 `x::geography` 吃成命名参数，生成 `rp.geom:geography` → `syntax error at or near ":"`。一律写 `cast(x as geography)`。
- **可空参数的类型推断**：JPQL 里 `(:keyword is null or col like ...)` 会让 Hibernate 把参数按 bytea 绑，PG 报 `operator does not exist: character varying ~~ bytea`；加 cast 又变成 `could not determine data type of parameter $5`。动态检索改用 Criteria（`FilingSpecifications`）。
- **冒烟脚本的中文**：Windows 下 `curl.exe` 的命令行参数按 ANSI 代码页转换，`-d '{"realName":"冒烟测试"}'` 会发出 GBK 字节，后端报 `Invalid UTF-8 middle byte 0xcc`。正文一律走 stdin（`--data-binary @-`）。
- **用 Maven 打包时 jar 被占用**：后端还在跑的话 `repackage` 会报 `Unable to rename ... .jar.original`，先停进程再打包。
- **中文路径下的 Maven**：`mvn` 在含中文的目录里会把 cwd 解成乱码（`ͽ`）导致 `no POM in this directory`，用 `mvn -f C:/hiking-build/backend/pom.xml`（ASCII 目录联接）绕过。