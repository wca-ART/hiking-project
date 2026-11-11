<!-- PR 模板：填完再点创建，别只写「更新」 -->
## 这个 PR 做了什么

<!-- 一句话说清；分点也行，但要有「为什么」 -->

## 归属与需求

- [ ] 我改动的目录属于我这块（见 CODEOWNERS）
- 涉及需求编号：
- 是否有**集中式文件**改动（`app/pages.json` / 后端父 `pom.xml` / `application.yml` / `deploy/compose.yml` / `docs/contracts/**` / `backend/common/**`）：
  - [ ] 有 → 已在 PR 里说明原因，并 @ 整合人
  - [ ] 没有

## 改了什么

<!-- 按文件/模块列，别贴整段代码 -->

| 文件 | 改动 |
| --- | --- |
|  |  |

## 自测

- [ ] `bash scripts/verify.sh backend` 通过（后端改动必填）
- [ ] `bash scripts/verify.sh web` 通过（前端改动必填）
- [ ] `bash scripts/verify.sh app` 通过（App 改动必填）
- [ ] 涉及接口的，`docs/contracts/openapi.yaml` 已同步

自测步骤与结果：

```
（贴关键日志/截图/curl 输出）
```

## 已知问题 / 待后续处理

<!-- 没写完的、临时绕过的、有坑的，都写在这里，别藏着 -->
- 

## 截图（UI 改动必填）

<!-- 拖进来即可 -->