import type { AppUser, AppUserInput, AppUserUpdateInput } from '../types'
import { endpoints } from './endpoints'
import { request } from './http'

const userPath = (id: string) => `${endpoints.users}/${encodeURIComponent(id)}`

export const userService = {
  list: () => request<AppUser[]>(endpoints.users),
  create: (input: AppUserInput) => request<AppUser>(endpoints.users, { method: 'POST', body: input }),
  update: (id: string, input: AppUserUpdateInput) => request<AppUser>(userPath(id), { method: 'PATCH', body: input }),
  resetPassword: (id: string, temporaryPassword: string) =>
    request<AppUser>(`${userPath(id)}/redefinir-senha`, { method: 'POST', body: { temporaryPassword } }),
}
