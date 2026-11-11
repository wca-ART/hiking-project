import { post, put } from './request'
import type { TokenResponse } from '@/types/api'

export function adminLogin(username: string, password: string) {
  return post<TokenResponse>('/admin/auth/login', { username, password })
}

export function changePassword(oldPassword: string, newPassword: string) {
  return put<void>('/admin/auth/password', { oldPassword, newPassword })
}