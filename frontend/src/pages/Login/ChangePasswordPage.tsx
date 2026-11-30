import { KeyRound } from 'lucide-react'
import { useState, type FormEvent } from 'react'
import logo from '../../assets/aera-logo.png'
import { Button, Field } from '../../components/common'
import { useAuth } from '../../hooks/useAuth'
import { ApiError } from '../../services'

export const PASSWORD_MIN_LENGTH = 12

/**
 * Troca de senha. Usada de forma obrigatoria quando o usuario entra com uma
 * senha temporaria definida por um administrador.
 */
export default function ChangePasswordPage({ onDone }: { onDone?: () => void }) {
  const { user, changePassword, logout } = useAuth()
  const [currentPassword, setCurrentPassword] = useState('')
  const [newPassword, setNewPassword] = useState('')
  const [confirmation, setConfirmation] = useState('')
  const [error, setError] = useState<string | null>(null)
  const [submitting, setSubmitting] = useState(false)
  const required = !!user?.mustChangePassword

  async function handleSubmit(event: FormEvent) {
    event.preventDefault()
    setError(null)
    if (newPassword.length < PASSWORD_MIN_LENGTH) return setError(`A nova senha deve ter pelo menos ${PASSWORD_MIN_LENGTH} caracteres.`)
    if (newPassword !== confirmation) return setError('A confirmação não confere com a nova senha.')
    setSubmitting(true)
    try {
      await changePassword(currentPassword, newPassword)
      onDone?.()
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Não foi possível alterar a senha.')
    } finally {
      setSubmitting(false)
    }
  }

  return <div className="auth-page">
    <section className="auth-card">
      <div className="auth-brand"><img src={logo} alt=""/><div><strong>AERA</strong><span>Gestão</span></div></div>
      <h1>{required ? 'Crie a sua senha' : 'Alterar senha'}</h1>
      <p>{required ? 'Você entrou com uma senha temporária. Defina uma senha pessoal para continuar.' : 'Informe a senha atual e a nova senha.'}</p>
      <form className="auth-form" onSubmit={handleSubmit} noValidate>
        {error && <div className="auth-message is-error" role="alert" style={{ whiteSpace: 'pre-line' }}>{error}</div>}
        <Field label={required ? 'Senha temporária' : 'Senha atual'} required>
          <input type="password" autoComplete="current-password" autoFocus maxLength={128} value={currentPassword} onChange={e => setCurrentPassword(e.target.value)}/>
        </Field>
        <Field label="Nova senha" required>
          <input type="password" autoComplete="new-password" minLength={PASSWORD_MIN_LENGTH} maxLength={64} value={newPassword} onChange={e => setNewPassword(e.target.value)}/>
        </Field>
        <p className="auth-hint">Mínimo de {PASSWORD_MIN_LENGTH} caracteres. Dica: use uma frase fácil de lembrar, como “meu cachorro adora surfar”.</p>
        <Field label="Confirmar nova senha" required>
          <input type="password" autoComplete="new-password" maxLength={64} value={confirmation} onChange={e => setConfirmation(e.target.value)}/>
        </Field>
        <Button type="submit" disabled={submitting || !currentPassword || !newPassword || !confirmation}><KeyRound size={18}/>{submitting ? 'Salvando...' : 'Salvar senha'}</Button>
      </form>
      <p className="auth-footer">{onDone && !required
        ? <button type="button" className="auth-link" onClick={onDone}>Cancelar</button>
        : <button type="button" className="auth-link" onClick={() => void logout()}>Sair</button>}</p>
    </section>
  </div>
}
