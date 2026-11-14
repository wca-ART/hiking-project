import { get, post } from './request'
import type { PageResult, WarningStatVO, WarningVO } from '@/types/api'

export interface WarningPayload {
  type: string
  level: string
  title: string
  content?: string
  routeId?: number
  validFrom?: string
  validTo?: string
}

export function listWarnings(status?: string, page = 1, size = 20) {
  return get<PageResult<WarningVO>>('/admin/warnings', { status, page, size })
}

export function publishWarning(payload: WarningPayload) {
  return post<WarningVO>('/admin/warnings', payload)
}

export function retractWarning(id: number) {
  return post<WarningVO>(`/admin/warnings/${id}/retract`)
}

/** 更正预警：原预警置 CORRECTED，新预警 correctedFrom 指向它并重新触达 */
export function correctWarning(id: number, payload: WarningPayload) {
  return post<WarningVO>(`/admin/warnings/${id}/correct`, payload)
}

/** 区间汇总：按时间区间分组返回多条统计（R20） */
export function warningStats(from?: string, to?: string) {
  return get<WarningStatVO[]>('/admin/warnings/stats', { from, to })
}

/** 单条预警触达统计 */
export function warningStat(id: number) {
  return get<WarningStatVO>(`/admin/warnings/${id}/stats`)
}

/** 天气源抓到的待确认预警 */
export function pendingWeather() {
  return get<WarningVO[]>('/admin/weather/pending')
}

export function confirmWeather(id: number) {
  return post<WarningVO>(`/admin/warnings/${id}/confirm`)
}

/** 手工灌入天气报文，便于演练（生产由定时任务拉取） */
export function ingestWeather(payload: unknown) {
  return post<{ created: number }>('/admin/weather/ingest', payload)
}
