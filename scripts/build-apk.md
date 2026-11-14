# 把 App 装到手机上

工程是 **uni-app x**（`.uvue` / `.uts`），本地 `npm`/Vite 编译不了，必须用 **HBuilderX**（4.0 以上，社区版免费）。

本机已装 HBuilderX **5.34.2026102909**，实际路径是 `D:\HbuilerX\HBuilderX\`（多嵌套了一层），
命令行在同目录的 `cli.exe`。第 3 节是**已经真跑通**的 CLI 云打包流程。

---

## 0. 先让手机能连到后端

```bash
# 查本机局域网 IP（当前这台是 10.242.206.169）
powershell -NoProfile -Command "Get-NetIPAddress -AddressFamily IPv4 | ? {\$_.IPAddress -notlike '127.*'} | select IPAddress,InterfaceAlias"
```

改 `app/api/env.uts` 里的 `BASE_URL`：

```ts
// 真机：手机和电脑连同一个 Wi-Fi（同一网段），填电脑的局域网 IP
export const BASE_URL: string = 'http://10.242.206.169:8080/api/v1'
```

> Android 模拟器才用 `http://10.0.2.2:8080/api/v1`。

**验证连通性**：手机浏览器打开 `http://10.242.206.169:8080/actuator/health`，
能看到 `{"status":"UP"}` 就说明网络通了。

连不上就查三件事：Windows 防火墙放行 8080（入站规则），后端是否绑定 `0.0.0.0`（默认就是），
手机是不是连了另一个 Wi-Fi / 开了移动数据。

---

## 1. 装 HBuilderX 并打开工程

1. 下载 <https://www.dcloud.io/hbuilderx.html>（选 **正式版 / App 开发版**，不要 Server 版）
2. 菜单 **文件 → 打开目录** → 选 `app/`（不是仓库根目录）
3. 打开后菜单 **运行 → 运行到手机或模拟器**，HBuilderX 会自动补全 `manifest.json` 的 AppID
   （首次会提示登录 DCloud 账号，用邮箱注册一个即可）

---

## 2. 方案 A：真机运行（调试最快，推荐）

手机 **USB 连电脑** → 开发者选项里打开 **USB 调试** → HBuilderX 顶部选到设备。

- 这是"调试基座"模式，改代码即时生效，定位/网络权限齐全
- 首次运行手机要允许：定位权限、通知权限、后台定位（选"始终允许"）
- 没法用 USB 时，可装"360 手机助手"或 HBuilderX 的 **Wi-Fi 真机运行**，手机与电脑同一网段即可

---

## 3. 方案 B：打 APK 装到手机（给别人用 / 测试机不在身边）

### 3.1 图形界面

HBuilderX → **发行 → 原生 App - 云打包**：平台 Android（勾 APK）、证书选自有证书（填下面 CLI 那套 keystore 信息）、不勾广告联盟。

### 3.2 命令行（已实测可用，2026-11-10）

前置：`cli.exe user info` 要能查到账号；账号必须在 <https://dev.dcloud.net.cn/pages/user/info> **绑定手机号**；
`app/manifest.json` 的 `appid` 不能为空（本项目 `__UNI__798D0DC`）。

```bash
cd /d/HbuilerX/HBuilderX

# 1) 预校验（只编译不打包，几十秒，能提前抓语法/配置错）
./cli.exe pack --project "C:\Users\LiuQi\Desktop\徒步报备\app" --platform android \
  --android.packagename com.hiking.trail --precheck true

# 2) 真打包（uni-app x 不能用公共测试证书，必须 androidpacktype 0 + 自有 keystore）
./cli.exe pack --project "C:\Users\LiuQi\Desktop\徒步报备\app" --platform android \
  --android.packagename com.hiking.trail --android.androidpacktype 0 \
  --android.certfile "C:\Users\LiuQi\Desktop\dsh_work\hiking.keystore" --android.certalias hiking \
  --android.certpassword hiking2026 --android.storepassword hiking2026 \
  --ignoreWarnings true
```

- 命令会**前台轮询**到结束（排队 + 打包，高峰期 20 分钟以上），建议后台跑：`run_in_background`。
- 成功时终末行是 `打包成功：` + `安装包下载地址: https://app.liuyingyong.cn/build/download/<uuid>`，
  本地 `app/unpackage/` 里**不会**落 APK，必须自己下：`curl -L -o hiking.apk "<该地址>"`（实测 200 / 13.7 MB）。
- 失败会给 `https://app.liuyingyong.cn/build/errorLog/<uuid>`，`web_fetch` 拿到云端 Gradle/Kotlin 报错原文。

```bash
# 自建签名证书（本项目用的就是这把，密码 hiking2026，有效期 100 年）
keytool -genkeypair -v -keystore hiking.keystore -alias hiking \
  -keyalg RSA -keysize 2048 -validity 36500 -dname "CN=Hiking Trail"
```

### 3.3 uvue 代码里会挂 Kotlin 编译的写法（改代码必看）

本地编译产物在 `app/unpackage/dist/build/app-android/.uniappx/android/src/*.kt`，
**能直接读**——uvue/uts 会转成 Kotlin，云端才真正 `:app:compileReleaseKotlin`。踩过的坑：

| 写法 | 云端报错 | 正确写法 |
| --- | --- | --- |
| `{ code: 1, data: null } as R` | `Null cannot be a value of a non-null type 'Any'` | 字段声明成 `data: any \| null` |
| `{} as FilingVO` | `No value passed for parameter 'id'/'status'…` | 写出全部必填字段：`{ id: 0, status: '' } as FilingVO` |
| `onUnhandledRejection()` | `Unresolved reference` | uvue App 生命周期没有它，删掉 |
| `onError(err: string)` | 签名不匹配 | `onError(err: any)` |
| `uni.vibrateShort({ success, fail })` | `No value passed for parameter 'type'` | 加 `type: 'medium'` |
| `setInterval(async () => …)` | `Function0<UTSPromise<Unit>>` vs `Function0<Unit>` | `setInterval(() => { p.then(...) })` |
| 把 `TrackPoint[]` 当另一类型数组传 | `UTSArray<Any>` vs `UTSArray<TrackPoint>` | 显式逐点 new 目标类型数组 |

**离线打包**（不依赖云、CI 可跑）要先下 DCloud 的 Android 离线 SDK（有版本匹配要求），
本机也没有 Android SDK/NDK，本项目暂不涉及，需要时再补。

---

## 4. 装好之后自测这条链路

1. 注册 / 登录（后端默认管理员是 `admin / Admin@123456`，App 端普通用户自己注册）
2. 首页选一条路线 → 路线详情 → 「按这条线报备」→ 填时间、同行人 → 提交
3. 报备详情里 **提交 → 打卡**，能看到"下次打卡时间"
4. **开始记录** → 后台跑起来（`track/live` 页面显示缓冲点数），走一段路看点数上涨
    —— 走 300 米外会弹"偏离计划线"的围栏提示
5. 回到网页管理端 `http://localhost:5173` 的「行程监控 → 轨迹回放」，应能看到刚才那条轨迹

---

## 5. 常见问题

| 现象 | 原因 / 解法 |
| --- | --- |
| 请求全部失败、状态码 `-1` 或 `ERR_CLEARTEXT_NOT_PERMITTED` | Android 9+ 默认禁止明文 HTTP。开发期用 USB 真机运行基座一般不受限；打正式包时要么把后端挂 HTTPS，要么在 `manifest.json` 的 android 节点加 `usesCleartextTraffic` |
| 定位一直是空 | 手机设置里把定位权限改成"始终允许"，并关掉省电优化/后台限制 |
| 页面白屏 | 看 HBuilderX 控制台报错；`pages.json` 里路径与 `pages/**/xxx.uvue` 文件名必须严格一致 |
| 打包提示 AppID 为空 | manifest.json 的 `appid` 现在是 `__UNI__798D0DC`；换新工程时 HBuilderX 登录后会自动申请 |
| 云打包报"尚未绑定手机号" | 去 <https://dev.dcloud.net.cn/pages/user/info> 绑定，然后重试 |
| 装到手机打开就"网络请求失败" | 先确认 `app/api/env.uts` 的 `BASE_URL` 不是 `10.0.2.2`（那是模拟器地址） |

## 出包记录

| 日期 | 版本 | 签名 | 体积 | 备注 |
| --- | --- | --- | --- | --- |
| 2026-11-10 | 0.1.0 (code 100) | 自有 keystore `hiking` | 14,361,070 B | 云打包 CLI 首次成功；`BASE_URL` 仍是 `10.0.2.2`（模拟器版），真机需改局域网 IP 重打 |
| — | 公共测试证书 | — | — | uni-app x **不支持**公共测试证书（`androidpacktype` 1/2 仅 uni-app） |