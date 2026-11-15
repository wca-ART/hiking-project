import { get } from './request'
import type { FilingVO, PageResult } from '@/types/api'

export interface FilingQuery {
  status?: string
  routeId?: number
  from?: string
  to?: string
  keyword?: string
  page?: number
  size?: number
  startAt?: string
  endAt?: string
}

export function listFilings(query: FilingQuery) {
  return get<PageResult<FilingVO>>('/admin/filings', query as Record<string, unknown>)
}

export function getFiling(id: number) {
  return get<FilingVO>(`/admin/filings/${id}`)
}
