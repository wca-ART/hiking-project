/** 枚举展示映射：只影响界面文案与标签颜色，不改动任何接口字段。 */
export type TagType = 'primary' | 'success' | 'info' | 'warning' | 'danger'

export interface EnumTag {
  label: string
  type: TagType
}

export const FILING_STATUS: Record<string, EnumTag> = {
  DRAFT: { label: '草稿', type: 'info' },
  SUBMITTED: { label: '待同行确认', type: 'warning' },
  FILED: { label: '已备案', type: 'primary' },
  ONGOING: { label: '进行中', type: 'success' },
  DONE: { label: '已完成', type: 'info' },
  CANCELED: { label: '已取消', type: 'danger' }
}

export const DIFFICULTY: Record<string, EnumTag> = {
  EASY: { label: '轻松', type: 'success' },
  MEDIUM: { label: '中等', type: 'primary' },
  HARD: { label: '困难', type: 'warning' },
  EXTREME: { label: '极难', type: 'danger' }
}

export const ROUTE_STATUS: Record<string, EnumTag> = {
  ACTIVE: { label: '启用', type: 'success' },
  DISABLED: { label: '停用', type: 'info' }
}

export const RISK_TYPE: Record<string, string> = {
  ROCKFALL: '落石',
  LANDSLIDE: '滑坡',
  FLASH_FLOOD: '山洪',
  STEEP: '陡坡',
  ANIMAL: '野生动物',
  LOST_SIGNAL: '信号盲区',
  OTHER: '其他'
}

export const RISK_LEVEL: Record<string, EnumTag> = {
  LOW: { label: '低', type: 'info' },
  MEDIUM: { label: '中', type: 'warning' },
  HIGH: { label: '高', type: 'danger' }
}

export const RISK_STATUS: Record<string, EnumTag> = {
  ACTIVE: { label: '生效', type: 'success' },
  DISABLED: { label: '停用', type: 'info' },
  EXPIRED: { label: '已过期', type: 'warning' }
}

export const RISK_SOURCE: Record<string, string> = {
  ADMIN: '管理员',
  USER: '用户上报',
  SYSTEM: '系统'
}

export const WARNING_TYPE: Record<string, string> = {
  WEATHER: '天气',
  ROCKFALL: '落石',
  ROAD: '道路',
  OTHER: '其他'
}

export const WARNING_LEVEL: Record<string, EnumTag> = {
  LOW: { label: '提示', type: 'info' },
  MEDIUM: { label: '重要', type: 'warning' },
  HIGH: { label: '紧急', type: 'danger' }
}

export const WARNING_STATUS: Record<string, EnumTag> = {
  DRAFT: { label: '草稿', type: 'info' },
  PENDING: { label: '待确认', type: 'warning' },
  PUBLISHED: { label: '已发布', type: 'success' },
  RETRACTED: { label: '已撤回', type: 'info' }
}

export const ANOMALY_TYPE: Record<string, string> = {
  TIMEOUT: '超时未打卡',
  DEVIATION: '偏离路线',
  STILL: '长时间静止'
}

export const ANOMALY_SEVERITY: Record<string, EnumTag> = {
  LOW: { label: '低', type: 'info' },
  MEDIUM: { label: '中', type: 'warning' },
  HIGH: { label: '高', type: 'danger' }
}

export const ANOMALY_STATUS: Record<string, EnumTag> = {
  OPEN: { label: '待处理', type: 'danger' },
  ACKED: { label: '已确认', type: 'warning' },
  CLOSED: { label: '已关闭', type: 'info' }
}

export function tagOf(map: Record<string, EnumTag>, key?: string | null): EnumTag {
  if (!key) {
    return { label: '—', type: 'info' }
  }
  return map[key] ?? { label: key, type: 'info' }
}

export function labelOf(map: Record<string, string>, key?: string | null): string {
  if (!key) {
    return '—'
  }
  return map[key] ?? key
}