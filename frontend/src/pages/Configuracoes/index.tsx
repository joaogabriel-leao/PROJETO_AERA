import { Building2, UsersRound } from 'lucide-react'
import { useEffect, useState, type ChangeEvent, type FormEvent } from 'react'
import { Button, Field, FormSection, PageHeader, SuccessText } from '../../components/common'
import { ApiError, institutionService } from '../../services'
import type { InstitutionInput } from '../../types'
import { UsersSection } from './UsersSection'

type Tab = 'instituicao' | 'usuarios'

const emptyForm: InstitutionInput = { name: '', cnpj: '', phone: '', email: '', address: '' }
const errorStyle = { color: '#c0392b', margin: '0 0 1rem', whiteSpace: 'pre-line' as const, fontWeight: 600, border: '1px solid #c0392b', borderRadius: 8, padding: '0.75rem 1rem', background: '#fdecea' }

export default function SettingsPage() {
  const [tab, setTab] = useState<Tab>('instituicao')
  const [form, setForm] = useState<InstitutionInput>(emptyForm)
  const [loading, setLoading] = useState(true)
  const [saving, setSaving] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const [success, setSuccess] = useState<string | null>(null)

  useEffect(() => {
    institutionService.get()
      .then(data => setForm({
        name: data.name ?? '',
        cnpj: data.cnpj ?? '',
        phone: data.phone ?? '',
        email: data.email ?? '',
        address: data.address ?? '',
      }))
      .catch(err => setError(err instanceof ApiError ? err.message : 'Não foi possível carregar os dados da instituição.'))
      .finally(() => setLoading(false))
  }, [])

  const field = (key: keyof InstitutionInput) => ({
    value: form[key],
    onChange: (event: ChangeEvent<HTMLInputElement>) => setForm(current => ({ ...current, [key]: event.target.value })),
  })

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    setError(null)
    setSuccess(null)
    setSaving(true)
    try {
      await institutionService.update(form)
      setSuccess('Dados da instituição salvos.')
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Não foi possível salvar os dados da instituição.')
    } finally {
      setSaving(false)
    }
  }

  return <>
    <PageHeader title="Configurações" description="Ajuste as informações e preferências da plataforma."/>
    <div className="settings-layout">
      <aside className="settings-nav">
        <button className={tab === 'instituicao' ? 'is-active' : undefined} onClick={() => setTab('instituicao')}><Building2 size={18}/>Instituição</button>
        <button className={tab === 'usuarios' ? 'is-active' : undefined} onClick={() => setTab('usuarios')}><UsersRound size={18}/>Usuários</button>
      </aside>
      <section className="settings-content">
        {tab === 'instituicao' ? <>
          <div className="settings-heading"><h2>Instituição</h2><p>Dados gerais da AERA Escolinha.</p></div>
          {error && <p role="alert" style={errorStyle}>{error}</p>}
          {success && <SuccessText>{success}</SuccessText>}
          <form onSubmit={handleSubmit} className="form-card compact-form">
            <FormSection title="Informações da instituição">
              <Field label="Nome" required wide><input placeholder="AERA Escolinha" {...field('name')}/></Field>
              <Field label="CNPJ"><input placeholder="00.000.000/0000-00" {...field('cnpj')}/></Field>
              <Field label="Telefone"><input placeholder="(00) 00000-0000" {...field('phone')}/></Field>
              <Field label="E-mail" wide><input type="email" placeholder="contato@instituicao.com" {...field('email')}/></Field>
              <Field label="Endereço" wide><input placeholder="Rua, número, bairro, cidade" {...field('address')}/></Field>
            </FormSection>
            <div className="form-actions"><Button type="submit" disabled={loading || saving}>{saving ? 'Salvando...' : 'Salvar alterações'}</Button></div>
          </form>
        </> : <UsersSection/>}
      </section>
    </div>
  </>
}
