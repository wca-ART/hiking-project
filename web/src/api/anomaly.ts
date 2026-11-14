import { get, post } from './request'
import type { AnomalyVO, PageResult } from '@/types/api'

export function listAnomalies(status?: string, page = 1, size = 20) {
  return get<PageResult<AnomalyVO>>('/admin/anomalies', { status, page, size })
}

export function anomalySummary() {
  return get<{ open: number }>('/admin/anomalies/summary')
}

export function getAnomaly(id: number) {
  return get<AnomalyVO>(`/admin/anomalies/${id}`)
}

export function disposeAnomaly(id: number, note: string, close = true) {
  return post<AnomalyVO>(`/admin/anomalies/${id}/dispose`, { note, close })
}
