import { post } from './request'
import type { ImportResult } from '@/types/api'

export interface ImportPayload {
  content: string
  routeId?: number
  defaultType?: string
  defaultLevel?: string
  name?: string
  difficulty?: string
  description?: string
}

export function importRiskPoints(payload: ImportPayload) {
  return post<ImportResult>('/admin/import/risk-points', payload)
}

export function importRoute(payload: ImportPayload) {
  return post<ImportResult>('/admin/import/routes', payload)
}
