import { LogIn } from 'lucide-react'
import { useState, type FormEvent } from 'react'
import logo from '../../assets/aera-logo.png'
import { Button, Field } from '../../components/common'
import { useAuth } from '../../hooks/useAuth'
import { ApiError } from '../../services'

export default function LoginPage() {
  const { login, sessionExpired } = useAuth()
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [error, setError] = useState<string | null>(null)
  const [submitting, setSubmitting] = useState(false)

  async function handleSubmit(event: FormEvent) {
    event.preventDefault()
    setError(null)
    setSubmitting(true)
    try {
      await login(email, password)
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Não foi possível conectar ao servidor.')
      setPassword('')
    } finally {
      setSubmitting(false)
    }
  }

  return <div className="auth-page">
    <section className="auth-card">
      <div className="auth-brand"><img src={logo} alt=""/><div><strong>AERA</strong><span>Gestão</span></div></div>
      <h1>Entrar</h1>
      <p>Acesso restrito aos membros da instituição.</p>
      <form className="auth-form" onSubmit={handleSubmit} noValidate>
        {sessionExpired && !error && <div className="auth-message is-info" role="status">Sua sessão expirou. Entre novamente.</div>}
        {error && <div className="auth-message is-error" role="alert">{error}</div>}
        <Field label="E-mail" required>
          <input type="email" autoComplete="username" autoFocus required maxLength={255} value={email} onChange={e => setEmail(e.target.value)}/>
        </Field>
        <Field label="Senha" required>
          <input type="password" autoComplete="current-password" required maxLength={128} value={password} onChange={e => setPassword(e.target.value)}/>
        </Field>
        <Button type="submit" disabled={submitting || !email || !password}><LogIn size={18}/>{submitting ? 'Entrando...' : 'Entrar'}</Button>
      </form>
      <p className="auth-footer">Esqueceu a senha? Fale com um administrador do sistema.</p>
    </section>
  </div>
}
