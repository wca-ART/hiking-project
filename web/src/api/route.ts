import { del, get, post, put } from './request'
import type { RiskPointVO, RouteVO, TrackPlaybackVO } from '@/types/api'

export interface RoutePayload {
  name: string
  difficulty: string
  description?: string
  line: number[][]
  status?: string
}

export interface RiskPointPayload {
  routeId?: number
  type: string
  level: string
  lng: number
  lat: number
  description?: string
  status?: string
  /** 有效期天数（不传 validTo 时用它，默认 30 天） */
  validDays?: number
  validFrom?: string
  validTo?: string
  source?: string
}

export function listRoutes() {
  return get<RouteVO[]>('/admin/routes')
}

export function createRoute(payload: RoutePayload) {
  return post<RouteVO>('/admin/routes', payload)
}

export function updateRoute(id: number, payload: RoutePayload) {
  return put<RouteVO>(`/admin/routes/${id}`, payload)
}

export function deleteRoute(id: number) {
  return del<void>(`/admin/routes/${id}`)
}

export function listRiskPoints(routeId?: number) {
  return get<RiskPointVO[]>('/admin/risk-points', { routeId })
}

export function createRiskPoint(payload: RiskPointPayload) {
  return post<RiskPointVO>('/admin/risk-points', payload)
}

export function updateRiskPoint(id: number, payload: RiskPointPayload) {
  return put<RiskPointVO>(`/admin/risk-points/${id}`, payload)
}

export function deleteRiskPoint(id: number) {
  return del<void>(`/admin/risk-points/${id}`)
}

export function getPlayback(filingId: number, tolerance = 5) {
  return get<TrackPlaybackVO>(`/admin/tracks/${filingId}`, { tolerance })
}