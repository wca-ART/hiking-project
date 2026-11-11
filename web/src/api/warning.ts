import { get, post } from './request'
import type { PageResult, WarningVO } from '@/types/api'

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