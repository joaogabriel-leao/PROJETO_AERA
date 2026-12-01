import { KeyRound, Pencil, Plus, Power, UsersRound, X } from 'lucide-react'
import { useCallback, useEffect, useState, type FormEvent } from 'react'
import { Button, DataTable, EmptyState, Field, StatusBadge, SuccessText } from '../../components/common'
import { useAuth } from '../../hooks/useAuth'
import { ApiError, userService } from '../../services'
import type { AppUser, UserRole } from '../../types'
import { roleLabels } from '../../utils/permissions'
import { PASSWORD_MIN_LENGTH } from '../Login/ChangePasswordPage'

const ROLES: UserRole[] = ['ADMIN', 'SECRETARIA']
const errorStyle = { color: '#c0392b', margin: '0 0 1rem', whiteSpace: 'pre-line', fontWeight: 600, border: '1px solid #c0392b', borderRadius: 8, padding: '0.75rem 1rem', background: '#fdecea' } as const

const message = (err: unknown, fallback: string) => err instanceof ApiError ? err.message : fallback
const formatDateTime = (value?: string | null) => value ? new Date(value).toLocaleString('pt-BR', { dateStyle: 'short', timeStyle: 'short' }) : 'Nunca'

/**
 * Gestao de usuarios (somente ADMIN). Nao ha cadastro publico: o admin cria a
 * conta com uma senha TEMPORARIA, que a pessoa troca no primeiro acesso.
 * Usuarios nao sao excluidos, apenas desativados.
 */
export function UsersSection() {
  const { user: me } = useAuth()
  const [users, setUsers] = useState<AppUser[]>([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState<string | null>(null)
  const [success, setSuccess] = useState<string | null>(null)
  const [creating, setCreating] = useState(false)
  const [resetting, setResetting] = useState<AppUser | null>(null)
  const [editing, setEditing] = useState<AppUser | null>(null)
  // Bloqueia os controles de linha enquanto uma acao esta em andamento.
  const [busy, setBusy] = useState(false)

  const load = useCallback(async () => {
    try {
      setUsers(await userService.list())
    } catch (err) {
      setError(message(err, 'Não foi possível carregar os usuários.'))
    } finally {
      setLoading(false)
    }
  }, [])

  useEffect(() => { void load() }, [load])

  async function run(action: () => Promise<unknown>, done: string) {
    setError(null)
    setSuccess(null)
    setBusy(true)
    try {
      await action()
      setSuccess(done)
      await load()
    } catch (err) {
      setError(message(err, 'Não foi possível concluir a operação.'))
    } finally {
      setBusy(false)
    }
  }

  return <div className="users-preview">
    <div className="settings-heading">
      <div><h2>Usuários</h2><p>Membros da instituição com acesso ao sistema e seus perfis.</p></div>
      {!creating && <Button variant="secondary" onClick={() => { setCreating(true); setResetting(null); setEditing(null) }}><Plus size={17}/>Adicionar usuário</Button>}
    </div>

    {success && <SuccessText>{success}</SuccessText>}
    {error && <p role="alert" style={errorStyle}>{error}</p>}

    {creating && <CreateUserForm
      onCancel={() => setCreating(false)}
      onSubmit={input => run(async () => { await userService.create(input); setCreating(false) },
        `Usuário criado. Repasse a senha temporária a ${input.name} por um canal seguro; a troca será exigida no primeiro acesso.`)}/>}

    {editing && <EditUserForm
      user={editing}
      onCancel={() => setEditing(null)}
      onSubmit={async input => {
        const changed = input.role !== editing.role || input.email !== editing.email
        if (changed && !window.confirm(`Salvar as alterações de ${editing.name}? As sessões abertas dessa pessoa serão encerradas.`)) return
        await run(async () => { await userService.update(editing.id, input); setEditing(null) }, `Dados de ${input.name} atualizados.`)
      }}/>}

    {resetting && <ResetPasswordForm
      user={resetting}
      onCancel={() => setResetting(null)}
      onSubmit={password => run(async () => { await userService.resetPassword(resetting.id, password); setResetting(null) },
        `Senha de ${resetting.name} redefinida. As sessões abertas dessa pessoa foram encerradas.`)}/>}

    <DataTable columns={['Nome', 'E-mail', 'Perfil', 'Status', 'Último acesso', 'Ações']}
      empty={<EmptyState icon={<UsersRound size={25}/>} title={loading ? 'Carregando...' : 'Nenhum usuário cadastrado.'} description="Os usuários da plataforma aparecerão aqui."/>}>
      {users.length > 0 && users.map(user => {
        const isMe = user.id === me?.id
        return <tr key={user.id}>
          <td>{user.name}{isMe && ' (você)'}</td>
          <td>{user.email}</td>
          <td>
            <select className="role-select" aria-label={`Perfil de ${user.name}`} value={user.role} disabled={isMe || busy}
              onChange={e => {
                const role = e.target.value as UserRole
                if (window.confirm(`Alterar o perfil de ${user.name} para ${roleLabels[role]}? As sessões abertas dessa pessoa serão encerradas.`)) {
                  void run(() => userService.update(user.id, { role }), 'Perfil alterado.')
                }
              }}>
              {ROLES.map(role => <option key={role} value={role}>{roleLabels[role]}</option>)}
            </select>
          </td>
          <td>
            <StatusBadge tone={user.active ? 'success' : 'neutral'}>{user.active ? 'Ativo' : 'Inativo'}</StatusBadge>
            {user.active && user.mustChangePassword && <small style={{ display: 'block', color: '#8296a1' }}>Aguardando troca de senha</small>}
          </td>
          <td>{formatDateTime(user.lastLoginAt)}</td>
          <td>
            {!isMe && <div className="users-actions">
              <Button variant="ghost" type="button" onClick={() => { setEditing(user); setCreating(false); setResetting(null) }}><Pencil size={14}/>Editar</Button>
              <Button variant="secondary" type="button" disabled={busy} onClick={() => {
                const verb = user.active ? 'Desativar' : 'Reativar'
                if (window.confirm(`${verb} o acesso de ${user.name}?`)) {
                  void run(() => userService.update(user.id, { active: !user.active }), user.active ? 'Acesso desativado. A sessão dessa pessoa foi encerrada.' : 'Acesso reativado.')
                }
              }}><Power size={14}/>{user.active ? 'Desativar' : 'Reativar'}</Button>
              {user.active && <Button variant="ghost" type="button" onClick={() => { setResetting(user); setCreating(false); setEditing(null) }}><KeyRound size={14}/>Redefinir senha</Button>}
            </div>}
          </td>
        </tr>
      })}
    </DataTable>
  </div>
}

function CreateUserForm({ onSubmit, onCancel }: { onSubmit: (input: { name: string; email: string; role: UserRole; temporaryPassword: string }) => Promise<void>; onCancel: () => void }) {
  const [name, setName] = useState('')
  const [email, setEmail] = useState('')
  const [role, setRole] = useState<UserRole>('SECRETARIA')
  const [temporaryPassword, setTemporaryPassword] = useState('')
  const [saving, setSaving] = useState(false)

  async function handleSubmit(event: FormEvent) {
    event.preventDefault()
    setSaving(true)
    try { await onSubmit({ name: name.trim(), email: email.trim(), role, temporaryPassword }) } finally { setSaving(false) }
  }

  return <form className="users-form" onSubmit={handleSubmit}>
    <Field label="Nome" required><input required maxLength={120} value={name} onChange={e => setName(e.target.value)}/></Field>
    <Field label="E-mail" required><input type="email" required maxLength={255} autoComplete="off" value={email} onChange={e => setEmail(e.target.value)}/></Field>
    <Field label="Perfil" required>
      <select value={role} onChange={e => setRole(e.target.value as UserRole)}>{ROLES.map(r => <option key={r} value={r}>{roleLabels[r]}</option>)}</select>
    </Field>
    <Field label={`Senha temporária (mín. ${PASSWORD_MIN_LENGTH})`} required>
      <input type="password" required minLength={PASSWORD_MIN_LENGTH} maxLength={64} autoComplete="new-password" value={temporaryPassword} onChange={e => setTemporaryPassword(e.target.value)}/>
    </Field>
    <div className="users-actions">
      <Button type="submit" disabled={saving}>{saving ? 'Salvando...' : 'Criar usuário'}</Button>
      <Button type="button" variant="ghost" onClick={onCancel}><X size={14}/>Cancelar</Button>
    </div>
  </form>
}

function ResetPasswordForm({ user, onSubmit, onCancel }: { user: AppUser; onSubmit: (password: string) => Promise<void>; onCancel: () => void }) {
  const [password, setPassword] = useState('')
  const [saving, setSaving] = useState(false)

  async function handleSubmit(event: FormEvent) {
    event.preventDefault()
    setSaving(true)
    try { await onSubmit(password) } finally { setSaving(false) }
  }

  return <form className="users-form" onSubmit={handleSubmit}>
    <Field label={`Nova senha temporária para ${user.name}`} required wide>
      <input type="password" required minLength={PASSWORD_MIN_LENGTH} maxLength={64} autoComplete="new-password" autoFocus value={password} onChange={e => setPassword(e.target.value)}/>
    </Field>
    <div className="users-actions">
      <Button type="submit" disabled={saving}>{saving ? 'Salvando...' : 'Redefinir senha'}</Button>
      <Button type="button" variant="ghost" onClick={onCancel}><X size={14}/>Cancelar</Button>
    </div>
  </form>
}

function EditUserForm({ user, onSubmit, onCancel }: { user: AppUser; onSubmit: (input: { name: string; email: string; role: UserRole }) => Promise<void>; onCancel: () => void }) {
  const [name, setName] = useState(user.name)
  const [email, setEmail] = useState(user.email)
  const [role, setRole] = useState<UserRole>(user.role)
  const [saving, setSaving] = useState(false)

  async function handleSubmit(event: FormEvent) {
    event.preventDefault()
    setSaving(true)
    try { await onSubmit({ name: name.trim(), email: email.trim(), role }) } finally { setSaving(false) }
  }

  return <form className="users-form" onSubmit={handleSubmit}>
    <Field label="Nome" required><input required maxLength={120} value={name} onChange={e => setName(e.target.value)}/></Field>
    <Field label="E-mail" required><input type="email" required maxLength={255} autoComplete="off" value={email} onChange={e => setEmail(e.target.value)}/></Field>
    <Field label="Perfil" required>
      <select value={role} onChange={e => setRole(e.target.value as UserRole)}>{ROLES.map(r => <option key={r} value={r}>{roleLabels[r]}</option>)}</select>
    </Field>
    <div className="users-actions">
      <Button type="submit" disabled={saving}>{saving ? 'Salvando...' : 'Salvar alterações'}</Button>
      <Button type="button" variant="ghost" onClick={onCancel}><X size={14}/>Cancelar</Button>
    </div>
  </form>
}
