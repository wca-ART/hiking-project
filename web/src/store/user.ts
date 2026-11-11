import { defineStore } from 'pinia'
import { adminLogin } from '@/api/auth'
import { TOKEN_KEY } from '@/api/request'

const USER_KEY = 'hiking.admin.user'

interface UserState {
  token: string
  username: string
  role: string
  userId: number | null
}

function load(): UserState {
  const raw = localStorage.getItem(USER_KEY)
  const token = localStorage.getItem(TOKEN_KEY) || ''
  if (!raw) {
    return { token, username: '', role: '', userId: null }
  }
  try {
    const parsed = JSON.parse(raw) as Omit<UserState, 'token'>
    return { token, ...parsed }
  } catch {
    return { token, username: '', role: '', userId: null }
  }
}

export const useUserStore = defineStore('user', {
  state: (): UserState => load(),
  getters: {
    loggedIn: (state) => Boolean(state.token)
  },
  actions: {
    async login(username: string, password: string) {
      const res = await adminLogin(username, password)
      this.token = res.accessToken
      this.username = res.username
      this.role = res.role
      this.userId = res.userId
      localStorage.setItem(TOKEN_KEY, res.accessToken)
      localStorage.setItem(
        USER_KEY,
        JSON.stringify({ username: res.username, role: res.role, userId: res.userId })
      )
    },
    logout() {
      this.token = ''
      this.username = ''
      this.role = ''
      this.userId = null
      localStorage.removeItem(TOKEN_KEY)
      localStorage.removeItem(USER_KEY)
    }
  }
})