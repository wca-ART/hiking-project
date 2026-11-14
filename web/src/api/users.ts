import { del, get, post } from './request'
import type { AdminUserVO, AppUserDetailVO, AppUserVO, PageResult } from '@/types/api'

/** 管理员账号（R3）：列表 + 新增 */
export function listAdmins() {
  return get<AdminUserVO[]>('/admin/users')
}

export interface CreateAdminPayload {
  username: string
  password: string
  realName?: string
  nickname?: string
}

/** 只有超管能建管理员 */
export function createAdmin(payload: CreateAdminPayload) {
  return post<AdminUserVO>('/admin/users', payload)
}

/** 撤除副管理员（仅超管）：返回 DELETED 彻底删除 / DISABLED 有历史记录改为停用 */
export function deleteAdmin(userId: number) {
  return del<string>(`/admin/users/${userId}`)
}

// ===================== 用户人员管理（App 注册用户） =====================

export interface AppUserQuery {
  keyword?: string
  page?: number
  size?: number
}

/** 分页查询 App 注册用户（role=USER） */
export function listAppUsers(params: AppUserQuery = {}) {
  return get<PageResult<AppUserVO>>('/admin/app-users', params as Record<string, unknown>)
}

/** 账号详情 + 该用户最近 100 条报备 */
export function getAppUser(id: number) {
  return get<AppUserDetailVO>(`/admin/app-users/${id}`)
}