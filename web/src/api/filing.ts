import { get, post, put } from './request'
import type { ChangeLogVO, CheckInVO, FilingVO, PageResult } from '@/types/api'

export interface FilingQuery {
  status?: string
  routeId?: number
  from?: string
  to?: string
  keyword?: string
  page?: number
  size?: number
}

export function listFilings(query: FilingQuery) {
  return get<PageResult<FilingVO>>('/admin/filings', query as Record<string, unknown>)
}

export function getFiling(id: number) {
  return get<FilingVO>(`/admin/filings/${id}`)
}

export function finishFiling(id: number) {
  return post<FilingVO>(`/admin/filings/${id}/finish`)
}

export function approveFiling(id: number) {
  return post<FilingVO>(`/admin/filings/${id}/approve`)
}

export function rejectFiling(id: number, reason: string) {
  return post<FilingVO>(`/admin/filings/${id}/reject`, { reason })
}

export function cancelFiling(id: number) {
  return post<FilingVO>(`/admin/filings/${id}/cancel`)
}

export function listCheckIns(id: number) {
  return get<CheckInVO[]>(`/admin/filings/${id}/checkins`)
}

export function listChangelog(id: number) {
  return get<ChangeLogVO[]>(`/admin/filings/${id}/changelog`)
}
