import type { CurrentUser } from '../types'
import { endpoints } from './endpoints'
import { ApiError, request, resetCsrfToken } from './http'

export const authService = {
  /** Retorna o usuario da sessao atual, ou null se nao houver sessao. */
  me: async () => {
    try {
      return await request<CurrentUser>(`${endpoints.auth}/me`, { skipUnauthorizedHandler: true })
    } catch (error) {
      if (error instanceof ApiError && error.status === 401) return null
      throw error
    }
  },
  login: async (email: string, password: string) => {
    const user = await request<CurrentUser>(`${endpoints.auth}/login`, { method: 'POST', body: { email, password }, skipUnauthorizedHandler: true })
    resetCsrfToken() // o backend gera um novo token CSRF no login
    return user
  },
  logout: async () => {
    try {
      await request<void>(`${endpoints.auth}/logout`, { method: 'POST', skipUnauthorizedHandler: true })
    } finally {
      resetCsrfToken()
    }
  },
  changePassword: async (currentPassword: string, newPassword: string) => {
    const user = await request<CurrentUser>(`${endpoints.auth}/senha`, { method: 'PATCH', body: { currentPassword, newPassword } })
    resetCsrfToken() // a sessao e renovada apos a troca de senha
    return user
  },
}
