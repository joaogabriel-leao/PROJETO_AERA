import type { UserRole } from '../types'

/*
 * Espelho da matriz de acesso do backend (SecurityConfig.java), usado SO para
 * esconder menus e botoes. Quem realmente protege os dados e o backend:
 * mesmo que alguem burle o frontend, a API responde 403.
 * Ao mudar uma regra, altere nos dois lugares.
 */
export type Permission =
  | 'alunos:ler' | 'alunos:editar'
  | 'patrimonio:ler' | 'patrimonio:editar'
  | 'financeiro:ler' | 'financeiro:editar'
  | 'usuarios:gerenciar'

const permissions: Record<UserRole, Permission[]> = {
  ADMIN: ['alunos:ler', 'alunos:editar', 'patrimonio:ler', 'patrimonio:editar', 'financeiro:ler', 'financeiro:editar', 'usuarios:gerenciar'],
  SECRETARIA: ['alunos:ler', 'alunos:editar', 'patrimonio:ler', 'patrimonio:editar'],
  FINANCEIRO: ['alunos:ler', 'financeiro:ler', 'financeiro:editar'],
}

export function can(role: UserRole | undefined, permission: Permission) {
  return !!role && permissions[role].includes(permission)
}

export const roleLabels: Record<UserRole, string> = {
  ADMIN: 'Administrador',
  SECRETARIA: 'Secretaria',
  FINANCEIRO: 'Financeiro',
}
