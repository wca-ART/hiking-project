# 枚举字典（唯一真相源）

> 规则：前后端必须引用本文件中的**字面量**，禁止各自另起名字（`filed` / `FILED` / `已备案` 混用）。
> 数据库存**大写英文码**，接口传输一律传码，中文只由前端映射。

## 1. 角色 Role

| 码 | 中文 | 说明 |
|---|---|---|
| `USER` | 出行者 | App 端用户 |
| `ADMIN` | 管理员 | Web 后台；只有默认管理员能新增其他管理员 |

## 2. 备案状态 FilingStatus

| 码 | 中文 | 说明 |
|---|---|---|
| `DRAFT` | 草稿 | 未提交，可自由修改 |
| `SUBMITTED` | 已提交 | 同行人未全部确认，**不进入推送名单** |
| `AUDITING` | 待审核 | 已提交/同行人全部确认，等管理员在管理端通过；**不进入推送名单** |
| `FILED` | 已备案 | 管理员审核通过，生成回执编号，进入预警推送名单 |
| `ONGOING` | 行中 | 到达计划开始时间或手动开始；打卡与轨迹采集中 |
| `DONE` | 已完成 | 结束出行，轨迹封存 |
| `CANCELED` | 已取消 | 终态；停止推送与异常检测 |

### 合法流转（非法流转统一返回 HTTP 409）

```
DRAFT     -> SUBMITTED, AUDITING, CANCELED
SUBMITTED -> AUDITING, FILED, DRAFT, CANCELED
AUDITING  -> FILED, DRAFT, CANCELED
FILED     -> ONGOING, CANCELED
ONGOING   -> DONE, CANCELED
DONE      -> (终态)
CANCELED  -> (终态)
```

### 审核（新增）

- 提交后无待确认同行人 → `AUDITING`；有同行人 → `SUBMITTED`，同行人全部确认后自动进 `AUDITING`
- 管理端通过：`POST /api/v1/admin/filings/{id}/approve` → `FILED`（生成回执编号、开始计时打卡、进入推送名单）
- 管理端驳回：`POST /api/v1/admin/filings/{id}/reject`，body `{"reason":"…"}` → `DRAFT`，用户修改后可重新提交
- `AUDITING` 不进推送名单、不能上报轨迹、不能开始行程

## 3. 同行人确认状态 CompanionStatus

| 码 | 中文 |
|---|---|
| `PENDING` | 待确认 |
| `CONFIRMED` | 已确认 |
| `DECLINED` | 已拒绝 |

## 4. 打卡与异常

| 枚举 | 码 | 中文 |
|---|---|---|
| AnomalyType | `TIMEOUT` | 超时未打卡 |
| AnomalyType | `DEVIATION` | 偏离路线 |
| AnomalyType | `STILL` | 长时间静止 |
| AnomalySeverity | `LOW` / `MEDIUM` / `HIGH` | 一般 / 较重 / 严重 |
| AnomalyStatus | `OPEN` / `ACKED` / `CLOSED` | 待处置 / 已处置 / 已关闭 |
| CheckInSource | `AUTO` / `MANUAL` | 自动定位打卡 / 手动打卡 |

## 5. 风险点位 RiskPoint

| 枚举 | 码 | 中文 |
|---|---|---|
| RiskType | `ROCKFALL` | 落石 |
| RiskType | `LANDSLIDE` | 滑坡塌方 |
| RiskType | `FLASH_FLOOD` | 山洪/涉水 |
| RiskType | `STEEP` | 陡坡/悬崖 |
| RiskType | `ANIMAL` | 野生动物 |
| RiskType | `LOST_SIGNAL` | 无信号区 |
| RiskType | `OTHER` | 其他 |
| RiskLevel | `LOW` / `MEDIUM` / `HIGH` | 低 / 中 / 高 |
| RiskSource | `ADMIN` / `IMPORT` / `FEEDBACK` | 管理员录入 / 批量导入 / 用户反馈合并 |
| RiskPointStatus | `ACTIVE` / `DISABLED` | 生效 / 停用（有效期外自动不参与预警） |

## 6. 预警 Warning

| 枚举 | 码 | 中文 |
|---|---|---|
| WarningType | `WEATHER` / `ROCKFALL` / `ROAD` / `OTHER` | 天气 / 落石 / 封路 / 其他 |
| WarningLevel | `LOW` / `MEDIUM` / `HIGH` | 提示 / 重要 / 紧急 |
| WarningStatus | `DRAFT` / `PENDING_CONFIRM` / `PUBLISHED` / `RETRACTED` / `CORRECTED` | 草稿 / 待人工确认 / 已发布 / 已撤回 / 已更正 |
| WarningHitStatus | `SENT` / `ACKED` / `FAILED` | 已下发 / 已确认 / 下发失败 |

## 7. 路线难度 Difficulty

| 码 | 中文 |
|---|---|
| `EASY` | 轻松 |
| `MEDIUM` | 中等 |
| `HARD` | 困难 |
| `EXTREME` | 极难 |

## 8. 联系方式可见范围 PrivacyScope

| 码 | 中文 | 含义 |
|---|---|---|
| `ADMIN` | 仅管理人员 | 默认，最安全 |
| `CONTACT` | 同行人可见 | 同行人之间可互见手机号 |
| `PUBLIC` | 公开 | 用户明确选择才允许 |

## 9. 反馈审核状态 FeedbackStatus

| 码 | 中文 |
|---|---|
| `PENDING` | 待审核 |
| `APPROVED` | 通过（已转为正式点位） |
| `REJECTED` | 驳回 |
| `MERGED` | 合并到已有点位 |