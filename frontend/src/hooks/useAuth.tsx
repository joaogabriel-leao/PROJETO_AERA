import { createContext, useCallback, useContext, useEffect, useMemo, useRef, useState, type ReactNode } from 'react'
import { authService } from '../services'
import { onUnauthorized } from '../services/http'
import type { CurrentUser } from '../types'
import { can, type Permission } from '../utils/permissions'

type AuthState = {
  /** undefined = ainda verificando a sessao; null = sem login. */
  user: CurrentUser | null | undefined
  /** Verdadeiro quando a sessao caiu sozinha (expirou ou foi encerrada pelo admin). */
  sessionExpired: boolean
  login: (email: string, password: string) => Promise<void>
  logout: () => Promise<void>
  changePassword: (currentPassword: string, newPassword: string) => Promise<void>
  can: (permission: Permission) => boolean
}

const AuthContext = createContext<AuthState | null>(null)

/*
 * Guarda o usuario logado APENAS em memoria. A prova de login e o cookie de
 * sessao HttpOnly, que o JavaScript nem consegue ler; ao recarregar a pagina,
 * perguntamos ao backend quem esta logado (GET /auth/me).
 */
export function AuthProvider({ children }: { children: ReactNode }) {
  const [user, setUser] = useState<CurrentUser | null | undefined>(undefined)
  const [sessionExpired, setSessionExpired] = useState(false)

  useEffect(() => {
    let active = true
    authService.me()
      .then(current => { if (active) setUser(current) })
      .catch(() => { if (active) setUser(null) })
    return () => { active = false }
  }, [])

  const userRef = useRef(user)
  useEffect(() => { userRef.current = user }, [user])

  useEffect(() => onUnauthorized(() => {
    if (userRef.current) setSessionExpired(true)
    setUser(null)
  }), [])

  const login = useCallback(async (email: string, password: string) => {
    const current = await authService.login(email, password)
    setSessionExpired(false)
    setUser(current)
  }, [])

  const logout = useCallback(async () => {
    try {
      await authService.logout()
    } finally {
      setSessionExpired(false)
      setUser(null)
    }
  }, [])

  const changePassword = useCallback(async (currentPassword: string, newPassword: string) => {
    setUser(await authService.changePassword(currentPassword, newPassword))
  }, [])

  const value = useMemo<AuthState>(() => ({
    user, sessionExpired, login, logout, changePassword,
    can: (permission: Permission) => can(user?.role, permission),
  }), [user, sessionExpired, login, logout, changePassword])

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>
}

// eslint-disable-next-line react-refresh/only-export-components
export function useAuth() {
  const context = useContext(AuthContext)
  if (!context) throw new Error('useAuth deve ser usado dentro de <AuthProvider>.')
  return context
}
