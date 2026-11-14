# 0002 地图：App 走高德插件，Web 走高德 JS API，离线只做「数据离线 + 瓦片缓存」

- 状态：已采纳（2026-11-12）
- 涉及：`app/components/AmapMap.uvue`、`app/pages/route/map.uvue`、`web/src/utils/amap.ts`、`app/store/offline.uts`

## 背景

1. App 端需要真实底图：要显示预设路线折线、沿线风险点，记录页要能看自己位置。
2. 徒步场景常在无信号区，希望「没网也能看路线和风险点」。
3. 管理端加路线时，敲经纬度不现实，需要在地图上点划建线。

## 决策

### App 端用高德，且必须通过 uni-map-amap 插件

uni-app x 内置 `<map>` 在 App 端是**腾讯地图**，manifest 里只有 `modules.uni-map.tencent`
这个开关，没有高德选项。要高德只能装插件市场的 `uni-map-amap`（插件 id 25947），
它提供独立的 `<amap>` 组件（`uni_modules/uni-map-amap/components/amap/amap.uvue`）。

代价：**必须自定义基座**（标准基座没有插件原生代码），云打包要走「自定义基座」流程。

组件用法（Android 1.4.0+）：

```vue
<amap :latitude="lat" :longitude="lng" :scale="14"
      :markers="markers" :polylines="polylines" :include-points="pts"
      :show-location="true" />
```

- 折线是 `polylines`（复数），点为 `{ longitude, latitude }`。
- marker 的 `iconPath` **必填**，项目里已生成 `app/static/map/*.png` 图钉。
- 地图上下文是 `uni.createAmapContext(mapId, component)`，不是 `createMapContext`。
- 未配 Key 时插件抛 `500013`（AMapAPIKey not configured），表现为地图空白。

### Key：一个 Key 绑定一组「包名 + SHA1」

高德控制台每申请一次，就是一个 Key 对应一个包名和一份证书指纹，不能混用：

| 用途 | PackageName | 签名 SHA1 | 说明 |
| --- | --- | --- | --- |
| 发布版 | `com.hiking.trail` | `1C:32:77:E4:9C:54:E5:52:87:DB:F0:82:2D:6A:51:AC:CB:8A:32:EB` | 来自 `dsh_work/hiking.keystore`（alias `hiking`） |
| 调试版 | `io.dcloud.uniappx` | `77:3F:21:FA:60:08:73:CB:9A:DB:90:8A:94:48:19:1C:0A:64:B8:76` | DCloud 标准基座，来自 `plugins/uniappx-launcher/base/android_base.apk` |

插件只认**一个** `com.amap.api.v2.apikey`，所以同一时间只能用其中一个：
自定义基座 + 自有证书 → 发布版 Key；用标准基座跑真机 → 调试版 Key。
发布时把发布版 Key 写进 `uni_modules/uni-map-amap/utssdk/app-android/AndroidManifest.xml`，
需要重新打自定义基座才生效。注意：自定义基座如果选「公共测试证书」，SHA1 就
不是上表的值，得从打出来的 apk 里重新提取。

### 离线：不做整省离线地图包

- 插件没有暴露 `AMapOfflineMap`，做不到整省离线下载。
- 数据离线（已实现）：`app/store/offline.uts` 缓存路线列表、路线详情、沿线风险点、
  全局风险点池；断网时地图页用 `loadRouteDetail()` 渲染并提示「离线包」。
- 底图瓦片：高德 SDK 自带磁盘缓存，看过的区域断网还能显示。
- 使用约定：出门前把路线点开一次，等于「缓存这条线」。

### Web 端用高德 JS API 2.0

`web/src/utils/amap.ts` 动态注入 `webapi.amap.com/maps?v=2.0`，Key 存 localStorage
（`hiking.amap.webkey` / `hiking.amap.websecurity`，也可用 `VITE_AMAP_JS_KEY`），
管理端右上角「地图 Key 设置」填写。注意 Web Key 是「Web端(JS API)」类型，
和上面两个 Android Key 不是同一个。

## 备选方案与为什么不选

- **内置 `<map>` + 腾讯 Key**：要另申请腾讯 key，且用户已在办高德，等于两套 key 两套坐标系。
- **web-view 嵌高德 H5 地图**：不用插件和基座，但底图瓦片无法离线、轨迹跟随卡顿、手势被 web-view 吃掉。
- **自写 UTS 插件包 AMap SDK**：能拿到 `AMapOfflineMap`，但要自己接生命周期、
  native-view 渲染和 maven 依赖，内部没有编译验证手段，风险高于收益。

## 后果

- 好处：App 端真底图 + 与后端 WGS-84 一致（高德 `AmapMap` 默认 GCJ-02，
  本项目坐标见 `docs/contracts/coordinate.md`，接线时务必确认是否需要转换）。
- 代价：每次云打包都要自定义基座；改 Key 也要重打基座；标准基座调试永远看不到地图。