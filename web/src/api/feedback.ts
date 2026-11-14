import { get, post } from './request'
import type { FeedbackVO, PageResult } from '@/types/api'

export function listFeedback(status?: string, page = 1, size = 20) {
  return get<PageResult<FeedbackVO>>('/admin/feedback', { status, page, size })
}

export interface ReviewPayload {
  /** APPROVE 新建风险点 / MERGE 并入已有风险点 / REJECT 驳回 */
  action: 'APPROVE' | 'MERGE' | 'REJECT'
  note?: string
  routeId?: number
  level?: string
  validDays?: number
  targetPointId?: number
}

export function reviewFeedback(id: number, payload: ReviewPayload) {
  return post<FeedbackVO>(`/admin/feedback/${id}/review`, payload)
}
