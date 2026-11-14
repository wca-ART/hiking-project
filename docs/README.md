# 文档区

| 目录 | 内容 | 谁维护 |
| --- | --- | --- |
| `contracts/` | 枚举、参数、坐标系、OpenAPI 接口契约 | 整合人（改动走 PR，别人只提 issue） |
| `adr/` | 架构决策记录，一条决策一个文件，编号递增 | 谁提出谁写 |

## 先看哪几份

1. `contracts/openapi.yaml` —— 所有接口的唯一事实来源，前端/App/后端都按它对接。
2. `contracts/enums.md` —— 状态机与枚举值，尤其备案状态流转（非法流转 409）。
3. `contracts/params.md` —— 判定阈值（打卡、偏离、静止、定位频率），后端 `Constants.java` 与之逐项对应。
4. `contracts/coordinate.md` —— 坐标统一 WGS-84，经纬度顺序 lng 在前；含 GeoTools/PostGIS 的踩坑清单。

## 约定

- 契约先改文档、再改代码；文档与代码不一致时以文档为准并提 issue。
- 新增接口必须同时更新 `openapi.yaml` 和对应的 DTO，不允许「先上代码后补文档」。
- 破坏性改动（改字段名、改语义）要写进 PR 描述，并在群里提前说一声。
- ADR 格式：背景 → 决策 → 备选方案与为什么不选 → 后果（好的坏的都写）。