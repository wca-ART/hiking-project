# TrailMap 地图接入交接文档

> 适用版本：徒步报备 App `v0.2.x`（Mock 阶段）
> 交接对象：地图模块负责人
> 当前状态：`TrailMap.uvue` 是**纯 CSS 示意图**，不包含任何地图 SDK、Key、瓦片或网络请求。地图负责人只需要替换组件内部实现，页面调用方式保持不变。

---

## 1. 边界与结论

- App 端**没有**接入高德 / 百度 / 腾讯 / MapLibre / Leaflet，也没有申请地图 Key。
- 当前 `TrailMap.uvue` 只做三件事：画计划线、画实际轨迹、画风险点/当前位置。
- 页面只依赖 `TrailMap` 的 props，不直接依赖任何地图 SDK。
- 真实地图接入后，`app/pages/route/detail.uvue`、`app/pages/track/live.uvue` 等页面**不需要改 props**。
- 地图负责人可以在自己的分支引入 `map-offline` / 离线瓦片 / 在线地图 SDK；不要在当前 App 代码里写死 Key。
- 坐标统一 **WGS-84**，数组顺序 **`[lng, lat]`**，`lng` 在前。

---

## 2. 文件与职责

| 文件 | 职责 | 谁维护 |
|---|---|---|
| `app/components/TrailMap.uvue` | 地图占位组件；对外暴露稳定 props | App / 地图共同约定 |
| `app/api/map-adapter.uts` | `MapPoint`、`MapMarker`、`MapData`、`MapAdapter` 类型定义；只有接口，没有实现 | 地图负责人实现适配器 |
| `app/pages/route/detail.uvue` | 路线预览：计划线 + 风险点 | App |
| `app/pages/track/live.uvue` | 实时轨迹：计划线 + 实际轨迹 + 风险点 | App |
| `app/pages/record/detail.uvue` | 轨迹回放入口；当前后端回放接口未开放 | App / 后端 |
| `app/uni_modules/map-offline/` | 离线地图模块占位，当前未启用 | 地图负责人 |

---

## 3. 坐标契约

### 3.1 统一格式

```ts
type MapPoint = {
  lng: number
  lat: number
}
```

- `lng`：经度，WGS-84。
- `lat`：纬度，WGS-84。
- 路线折线仍然是 `number[][]`，每个元素是 `[lng, lat]`：

```json
[[120.1150, 30.2400], [120.1220, 30.2435]]
```

### 3.2 禁止在页面层转换坐标系

- 页面、API 层都按 WGS-84 传递。
- 如果真实地图 SDK 使用 GCJ-02，**只允许在地图适配器内部转换**，页面拿到的仍然是 WGS-84。
- 文档约定的 `app/uni_modules/trail-core/utssdk/coord.uts` 当前仓库里没有；GCJ-02 → WGS-84 的转换需要地图负责人/D 模块补齐。App 层不私自实现隐式转换。

---

## 4. TrailMap 组件接口

### 4.1 Props

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `planLine` | `MapPoint[]` | `[]` | 计划路线折线，WGS-84 |
| `trackLine` | `MapPoint[]` | `[]` | 已记录的实际轨迹，按时间顺序 |
| `markers` | `MapMarker[]` | `[]` | 风险点/起点/终点/当前位置标记 |
| `mode` | `string` | `'preview'` | `'preview'` 预览、`'live'` 实时、`'replay'` 回放 |
| `height` | `number` | `200` | 地图可视高度，单位 px |
| `hint` | `string` | `''` | 地图下方提示文案，例如“计划线已加载” |

`MapMarker`：

```ts
type MapMarker = {
  id: number
  lng: number
  lat: number
  kind: string        // 'risk' | 'start' | 'end' | 'me'
  title: string
  level?: string      // 'HIGH' | 'MEDIUM' | 'LOW'，仅风险点使用
}
```

约定：

- `kind === 'risk'` 时按 `level` 显示红/黄/绿风险标记。
- `kind === 'start'` / `'end'` 用于起终点；当前 Mock 页面主要传风险点。
- `kind === 'me'` 预留给“我的位置”；当前占位组件用 `trackLine` 最后一个点画当前位置。
- `markers` 的 `title` 是点击后的展示文案。

### 4.2 事件

> **当前 CSS 占位组件没有 `$emit`。** 下面是对外事件契约；地图负责人接入真实地图时必须补齐，页面可以按需监听，不监听不影响现有功能。

| 事件 | 参数 | 触发时机 | 地图负责人要做的事 |
|---|---|---|---|
| `ready` | 无 | 地图首次渲染完成、首帧可交互后 | 在 `onReady` / 首次 `setData` 后 `$emit('ready')` |
| `riskTap` | `MapMarker` | 用户点击风险点标记 | 把被点击的 marker 原样 `$emit('riskTap', marker)` |

页面示例（未来接入时可加）：

```html
<TrailMap
  :plan-line="planLine"
  :track-line="trackLine"
  :markers="markers"
  mode="live"
  :height="220"
  :hint="hint"
  @ready="onMapReady"
  @riskTap="onRiskTap"
/>
```

当前占位组件点击风险点只做 `uni.showToast({ title: marker.title })`，没有向页面发事件。替换实现时建议保留 toast 作为兜底，同时发 `riskTap`。

---

## 5. MapData 与 MapAdapter

`app/api/map-adapter.uts` 当前内容：

```ts
export type MapData = {
  mode: string                 // preview | live | replay
  planLine: MapPoint[]
  trackLine: MapPoint[]
  markers: MapMarker[]
  current?: MapPoint           // 可选；没有时适配器取 trackLine 最后一个点
}

export type MapAdapter = {
  setData(data: MapData): void
  fitBounds(): void
  setMode(mode: string): void
  destroy(): void
}
```

### 5.1 方法语义

| 方法 | 语义 | 调用时机 |
|---|---|---|
| `setData(data)` | 全量更新计划线、轨迹、markers、当前位置 | props 变化 / 新轨迹点追加后 |
| `fitBounds()` | 按当前所有点自动缩放至合适视野 | 首次加载、切换路线、回放开始 |
| `setMode(mode)` | 切换 preview/live/replay 的交互与视觉 | 页面 mode 变化 |
| `destroy()` | 销毁地图实例、移除监听、释放资源 | 组件卸载 / 页面卸载 |

### 5.2 实现建议

- `setData` 要**幂等**：实时模式每 3 秒追加一个点，可以复用已有的 polyline，不要每次重建整个地图。
- `fitBounds` 不要在每个轨迹点都调用，否则地图会不停跳动；只在首次/路线切换/用户点“回到全程”时调用。
- `current` 优先使用传入值；没有时取 `trackLine[trackLine.length - 1]`。
- `markers` 的 `id` 用于增量更新，避免重复创建 marker。
- 所有坐标进入适配器前都应是 WGS-84；GCJ-02 转换只在适配器内部做。

---

## 6. 页面当前怎么用

### 6.1 路线预览

`app/pages/route/detail.uvue`：

```html
<TrailMap :plan-line="planLine" :markers="markers" mode="preview" :height="220" />
```

- `planLine` 来自 `RouteDetailVO.line`。
- `markers` 来自 `RouteDetailVO.riskPoints`。
- `mode="preview"`，不显示实际轨迹。

### 6.2 实时轨迹

`app/pages/track/live.uvue`：

```html
<TrailMap
  :plan-line="planLine"
  :track-line="trackLine"
  :markers="markers"
  mode="live"
  :height="220"
  :hint="hint"
/>
```

- `planLine` 来自报备关联路线的 `line`。
- `trackLine` 由 MockWalker 或真实 `TrailSession` 追加。
- `markers` 是路线风险点。
- `mode="live"`，当前位置取 `trackLine` 最后一点。

### 6.3 回放

`app/pages/record/detail.uvue` 目前是说明页，尚未接地图。后端提供回放接口后：

- 用 `mode="replay"`。
- `planLine` 传计划线，`trackLine` 传回放轨迹。
- 可增加播放进度，但**不要改变 TrailMap 现有 props 契约**；如需新 prop，先和 App 约定版本。

---

## 7. 真实地图替换步骤

### 第 1 步：保留组件外壳

保留 `app/components/TrailMap.uvue` 文件路径、组件名和 props 名称/类型。页面通过 `import TrailMap from '@/components/TrailMap.uvue'` 使用它，路径不能变。

### 第 2 步：替换模板内部

把当前 `.map-frame` / `.canvas` / CSS 线段 / 触摸平移 / slider 替换为真实地图容器。

建议保留：

- 外层 `.wrap`；
- `hint` 文案；
- 空数据提示；
- 底部“由地图负责人接入真实地图”的说明（可改为真实地图来源/离线包说明）。

可以删除：

- `.seg`、`.dot`、`.current` 等 CSS 示意图；
- 自定义 `onTouchStart/onTouchMove` 平移；
- `zoom` / `panX` / `panY` 及缩放 slider（真实地图自带手势）。

### 第 3 步：实现 MapAdapter

在 `app/api/map-adapter.uts` 或新文件中实现 `MapAdapter`，把 `MapData` 映射到真实地图：

- `planLine` → 蓝色计划线；
- `trackLine` → 橙色实际轨迹；
- `markers` → 风险点 marker（HIGH 红、MEDIUM 黄、LOW 绿）；
- `current` → 当前位置蓝点；
- `fitBounds` → 计算所有点的 bounds；
- `setMode` → 切换交互/图层；
- `destroy` → 清理。

### 第 4 步：接事件

- 地图首帧完成后 `$emit('ready')`。
- 风险点点击后 `$emit('riskTap', marker)`。
- 如果地图 SDK 有加载失败事件，建议在组件内部 `uni.showToast` 兜底，不要让页面白屏。

### 第 5 步：生命周期

- 组件卸载/页面卸载时调用 `adapter.destroy()`。
- 监听器、定时器、定位订阅必须解绑。
- 页面切换 tab 后返回，不应重复创建多个地图实例。

### 第 6 步：坐标与离线

- 所有 props 坐标按 WGS-84 接收。
- 如 SDK 需要 GCJ-02，只在适配器内部转；不要改页面数据。
- 离线瓦片/`map-offline` 的启用方式由地图负责人在自己的模块内处理；App 页面不感知。

### 第 7 步：验收

- 用同一条路线对比：计划线、轨迹、风险点位置与 Mock 示意图一致。
- 空数据时显示“暂无路线数据”，不白屏。
- `planLine` / `trackLine` / `markers` 更新后地图能增量刷新。
- 点击风险点能拿到 `MapMarker`。
- 页面返回再进入，地图不重复叠加、不泄漏。
- 真机 Android 上拖动地图不会带动外层页面滚动。

---

## 8. 不要做的事

- 不要把地图 Key 写进 `TrailMap.uvue`、页面或仓库明文配置。
- 不要在页面层做 GCJ-02/WGS-84 隐式转换。
- 不要改 `TrailMap` 的 props 名称/类型；需要扩展先和 App 约定。
- 不要把真实地图 SDK 直接塞进 `app/pages/*`；页面只认 `TrailMap`。
- 不要删除空态和错误兜底，否则地图加载失败会白屏。
- 不要在当前分支启用需要 Key 的在线地图；等地图负责人分支合并。

---

## 9. 快速自检清单

- [ ] `TrailMap.uvue` 仍导出默认组件，路径不变。
- [ ] props 仍是 `planLine/trackLine/markers/mode/height/hint`。
- [ ] 坐标仍是 WGS-84，`lng` 在前。
- [ ] `@ready`、`@riskTap` 已实现（或明确暂不支持）。
- [ ] `MapAdapter.setData/fitBounds/setMode/destroy` 已实现。
- [ ] 空数据不白屏。
- [ ] 页面卸载后地图实例已销毁。
- [ ] 没有把 Key、瓦片账号、私有 token 提交到仓库。