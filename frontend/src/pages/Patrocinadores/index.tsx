import { Eye, HandHeart, Pencil, Plus, Save, Search, Trash2, X } from 'lucide-react'
import { useCallback, useEffect, useState } from 'react'
import type { FormEvent } from 'react'
import { Link, useNavigate, useParams } from 'react-router-dom'
import { Breadcrumb, Button, DataTable, EmptyState, ErrorText, Field, FormSection, PageHeader, SuccessText } from '../../components/common'
import { useFlashMessage } from '../../hooks/useFlashMessage'
import { sponsorService, ApiError } from '../../services'
import type { Sponsor, SponsorInput } from '../../types'

const EMPTY_FORM: SponsorInput = { name: '', cnpj: '', contactName: '', phone: '', email: '', address: '', notes: '' }

// Exibe o CNPJ com pontuacao (XX.XXX.XXX/XXXX-XX). Valor vazio ou fora do padrao aparece como esta.
function formatarCnpj(cnpj?: string | null): string {
  if (!cnpj) return '—'
  return cnpj.replace(/^(\d{2})(\d{3})(\d{3})(\d{4})(\d{2})$/, '$1.$2.$3/$4-$5')
}

// Regras do cadastro (espelham o backend). Uma mensagem por problema.
function validarPatrocinador(form: SponsorInput): string[] {
  const problemas: string[] = []
  if (!form.name.trim()) problemas.push('Nome da empresa: campo obrigatório. Informe o nome.')
  else if (form.name.trim().length > 120) problemas.push(`Nome da empresa: máximo de 120 caracteres (você digitou ${form.name.trim().length}). Reduza o texto.`)
  const digitos = form.cnpj.replace(/\D/g, '')
  if (digitos.length > 0 && digitos.length !== 14) problemas.push('CNPJ inválido: informe os 14 dígitos do CNPJ.')
  if (form.contactName.trim().length > 100) problemas.push(`Responsável: máximo de 100 caracteres (você digitou ${form.contactName.trim().length}). Reduza o texto.`)
  if (form.phone.trim().length > 30) problemas.push(`Telefone: máximo de 30 caracteres (você digitou ${form.phone.trim().length}). Reduza o texto.`)
  if (form.email.trim().length > 255) problemas.push(`E-mail: máximo de 255 caracteres (você digitou ${form.email.trim().length}). Reduza o texto.`)
  if (form.address.trim().length > 255) problemas.push(`Endereço: máximo de 255 caracteres (você digitou ${form.address.trim().length}). Reduza o texto.`)
  if (form.notes.trim().length > 255) problemas.push(`Observações: máximo de 255 caracteres (você digitou ${form.notes.trim().length}). Reduza o texto.`)
  if (form.email.trim() && !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(form.email.trim())) problemas.push('E-mail inválido. Exemplo: contato@empresa.com.br.')
  return problemas
}

export function SponsorsList() {
  const flashMessage = useFlashMessage()
  const [successMessage, setSuccessMessage] = useState<string | null>(flashMessage)
  const [actionError, setActionError] = useState<string | null>(null)
  const [toDelete, setToDelete] = useState<Sponsor | null>(null)
  const [deleting, setDeleting] = useState(false)
  const [sponsors, setSponsors] = useState<Sponsor[]>([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState<string | null>(null)

  const [search, setSearch] = useState('')
  const [page, setPage] = useState(0)
  const [totalPages, setTotalPages] = useState(0)
  const [totalElements, setTotalElements] = useState(0)
  const size = 20

  const fetchSponsors = useCallback(async () => {
    setLoading(true)
    setError(null)
    try {
      const result = await sponsorService.list({ search: search.trim() || undefined, page, size })
      setSponsors(result.content)
      setTotalPages(result.totalPages)
      setTotalElements(result.totalElements)
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Não foi possível carregar os patrocinadores.')
      setSponsors([])
    } finally {
      setLoading(false)
    }
  }, [search, page])

  useEffect(() => {
    fetchSponsors()
  }, [fetchSponsors])

  // Exclui o patrocinador confirmado e recarrega a lista (volta uma pagina se era o ultimo da pagina).
  async function handleDelete() {
    if (!toDelete) return
    setDeleting(true)
    setActionError(null)
    setSuccessMessage(null)
    try {
      await sponsorService.delete(toDelete.id)
      setSuccessMessage(`Patrocinador ${toDelete.name} excluído com sucesso!`)
      setToDelete(null)
      if (sponsors.length === 1 && page > 0) setPage(page - 1)
      else await fetchSponsors()
    } catch (err) {
      setActionError(err instanceof ApiError ? err.message : 'Não foi possível excluir o patrocinador.')
      setToDelete(null)
    } finally {
      setDeleting(false)
    }
  }

  return (
    <>
      <PageHeader
        title="Patrocinadores"
        description="Empresas que fazem doações para a AERA."
        action={<Link className="button button-primary" to="/patrocinadores/novo"><Plus size={18} />Cadastrar patrocinador</Link>}
      />

      {successMessage && <SuccessText onClose={() => setSuccessMessage(null)}>{successMessage}</SuccessText>}
      {actionError && <ErrorText onClose={() => setActionError(null)}>{actionError}</ErrorText>}
      {toDelete && (
        <section className="card detail-card" style={{ marginBottom: '1rem', minHeight: 0 }}>
          <h2>Excluir patrocinador</h2>
          <p>Tem certeza que deseja excluir o patrocinador <strong>{toDelete.name}</strong>?</p>
          <div className="form-actions">
            <Button variant="secondary" onClick={() => setToDelete(null)} disabled={deleting}><X size={18} />Cancelar</Button>
            <Button variant="ghost" onClick={handleDelete} disabled={deleting}><Trash2 size={18} />{deleting ? 'Excluindo...' : 'Confirmar exclusão'}</Button>
          </div>
        </section>
      )}

      <section className="card list-card">
        <div className="toolbar">
          <form className="search-input" onSubmit={(e: FormEvent<HTMLFormElement>) => { e.preventDefault(); setPage(0); fetchSponsors() }} style={{ display: 'flex', alignItems: 'center' }}>
            <Search size={18} />
            <input
              aria-label="Buscar por nome, responsável ou CNPJ"
              placeholder="Buscar por nome, responsável ou CNPJ"
              value={search}
              onChange={(e) => setSearch(e.target.value)}
            />
          </form>
        </div>

        <DataTable
          columns={['Empresa', 'Responsável', 'CNPJ', 'Telefone', 'Ações']}
          empty={
            loading ? (
              <EmptyState icon={<HandHeart size={25} />} title="Carregando patrocinadores..." />
            ) : error ? (
              <EmptyState icon={<HandHeart size={25} />} title="Erro ao carregar." description={error} action={<Button variant="secondary" onClick={() => fetchSponsors()}>Tentar novamente</Button>} />
            ) : (
              <EmptyState icon={<HandHeart size={25} />} title="Nenhum patrocinador cadastrado." description="Cadastre as empresas que doam para a AERA." action={<Link className="button button-primary" to="/patrocinadores/novo"><Plus size={17} />Cadastrar primeiro patrocinador</Link>} />
            )
          }
        >
          {!loading && !error && sponsors.length > 0
            ? sponsors.map((sponsor) => (
                <tr key={sponsor.id}>
                  <td>{sponsor.name}</td>
                  <td>{sponsor.contactName || '—'}</td>
                  <td>{formatarCnpj(sponsor.cnpj)}</td>
                  <td>{sponsor.phone || '—'}</td>
                  <td>
                    <Link className="icon-button" to={`/patrocinadores/${sponsor.id}`} aria-label={`Ver detalhes de ${sponsor.name}`}><Eye size={18} /></Link>
                    <Link className="icon-button" to={`/patrocinadores/${sponsor.id}/editar`} aria-label={`Editar ${sponsor.name}`}><Pencil size={18} /></Link>
                    <button className="icon-button" type="button" aria-label={`Excluir ${sponsor.name}`} onClick={() => setToDelete(sponsor)}><Trash2 size={18} /></button>
                  </td>
                </tr>
              ))
            : null}
        </DataTable>

        <div className="pagination">
          <span>
            {totalElements === 0
              ? 'Mostrando 0 registros'
              : `Página ${page + 1} de ${Math.max(totalPages, 1)} — ${totalElements} registro(s)`}
          </span>
          <div>
            <button disabled={page <= 0 || loading} onClick={() => setPage((p) => Math.max(0, p - 1))}>Anterior</button>
            <button disabled={page >= totalPages - 1 || loading} onClick={() => setPage((p) => p + 1)}>Próximo</button>
          </div>
        </div>
      </section>
    </>
  )
}

// Cadastro (/patrocinadores/novo) e edicao (/patrocinadores/:id/editar) compartilham o formulario.
export function SponsorForm() {
  const { id } = useParams<{ id: string }>()
  const isEdit = Boolean(id)
  const navigate = useNavigate()
  const [form, setForm] = useState<SponsorInput>(EMPTY_FORM)
  const [loading, setLoading] = useState(isEdit)
  const [loadError, setLoadError] = useState<string | null>(null)
  const [saving, setSaving] = useState(false)
  const [error, setError] = useState<string | null>(null)

  useEffect(() => {
    if (!id) return
    let active = true
    sponsorService.getById(id)
      .then((s) => {
        if (!active) return
        setForm({
          name: s.name,
          cnpj: s.cnpj ?? '',
          contactName: s.contactName ?? '',
          phone: s.phone ?? '',
          email: s.email ?? '',
          address: s.address ?? '',
          notes: s.notes ?? '',
        })
      })
      .catch((err) => { if (active) setLoadError(err instanceof ApiError ? err.message : 'Não foi possível carregar o patrocinador.') })
      .finally(() => { if (active) setLoading(false) })
    return () => { active = false }
  }, [id])

  function updateField<K extends keyof SponsorInput>(key: K, value: SponsorInput[K]) {
    setForm((prev) => ({ ...prev, [key]: value }))
  }

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    setError(null)

    const problemas = validarPatrocinador(form)
    if (problemas.length > 0) {
      setError(problemas.join('\n'))
      window.scrollTo({ top: 0, behavior: 'smooth' })
      return
    }

    // Vazio vai como texto vazio: no cadastro o backend grava nulo; na edicao limpa o campo.
    const payload: SponsorInput = {
      name: form.name.trim(),
      cnpj: form.cnpj.replace(/\D/g, ''),
      contactName: form.contactName.trim(),
      phone: form.phone.trim(),
      email: form.email.trim(),
      address: form.address.trim(),
      notes: form.notes.trim(),
    }

    setSaving(true)
    try {
      if (isEdit && id) {
        const saved = await sponsorService.update(id, payload)
        navigate(`/patrocinadores/${id}`, { state: { success: `Alterações do patrocinador ${saved.name} salvas com sucesso!` } })
      } else {
        const saved = await sponsorService.create(payload)
        navigate('/patrocinadores', { state: { success: `Patrocinador ${saved.name} cadastrado com sucesso!` } })
      }
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Não foi possível salvar o patrocinador. Tente novamente.')
      window.scrollTo({ top: 0, behavior: 'smooth' })
    } finally {
      setSaving(false)
    }
  }

  const title = isEdit ? 'Editar patrocinador' : 'Cadastrar patrocinador'

  if (loading) {
    return <><Breadcrumb items={['Patrocinadores', title]} /><EmptyState icon={<HandHeart size={25} />} title="Carregando patrocinador..." /></>
  }
  if (loadError) {
    return (
      <>
        <Breadcrumb items={['Patrocinadores', title]} />
        <EmptyState icon={<HandHeart size={25} />} title="Patrocinador não encontrado." description={loadError} action={<Link className="button button-primary" to="/patrocinadores">Voltar para a lista</Link>} />
      </>
    )
  }

  return (
    <>
      <Breadcrumb items={['Patrocinadores', title]} />
      <PageHeader title={title} description={isEdit ? 'Altere as informações e salve.' : 'Cadastre a empresa que faz doações para a AERA.'} />
      {error && <ErrorText onClose={() => setError(null)}>{error}</ErrorText>}
      <form onSubmit={handleSubmit} className="form-card" noValidate>
        <FormSection title="Empresa" description="Dados de identificação da empresa doadora.">
          <Field label="Nome da empresa" required>
            <input maxLength={120} value={form.name} onChange={(e) => updateField('name', e.target.value)} />
          </Field>
          <Field label="CNPJ">
            <input maxLength={18} placeholder="Somente números ou com pontuação" value={form.cnpj} onChange={(e) => updateField('cnpj', e.target.value)} />
          </Field>
          <Field label="Responsável">
            <input maxLength={100} value={form.contactName} onChange={(e) => updateField('contactName', e.target.value)} />
          </Field>
        </FormSection>

        <FormSection title="Contato">
          <Field label="Telefone">
            <input maxLength={30} value={form.phone} onChange={(e) => updateField('phone', e.target.value)} />
          </Field>
          <Field label="E-mail">
            <input type="email" maxLength={255} value={form.email} onChange={(e) => updateField('email', e.target.value)} />
          </Field>
          <Field label="Endereço" wide>
            <input maxLength={255} value={form.address} onChange={(e) => updateField('address', e.target.value)} />
          </Field>
          <Field label="Observações" wide>
            <textarea rows={4} maxLength={255} value={form.notes} onChange={(e) => updateField('notes', e.target.value)} />
          </Field>
        </FormSection>

        <div className="form-actions">
          <Link className="button button-secondary" to={isEdit && id ? `/patrocinadores/${id}` : '/patrocinadores'}>Cancelar</Link>
          <Button type="submit" disabled={saving}>
            <Save size={18} />
            {saving ? 'Salvando...' : isEdit ? 'Salvar alterações' : 'Salvar patrocinador'}
          </Button>
        </div>
      </form>
    </>
  )
}

export function SponsorDetails() {
  const { id } = useParams<{ id: string }>()
  const navigate = useNavigate()
  const flashMessage = useFlashMessage()
  const [successMessage, setSuccessMessage] = useState<string | null>(flashMessage)

  const [sponsor, setSponsor] = useState<Sponsor | null>(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState<string | null>(null)
  const [actionError, setActionError] = useState<string | null>(null)
  const [confirmingDelete, setConfirmingDelete] = useState(false)
  const [deleting, setDeleting] = useState(false)

  useEffect(() => {
    if (!id) return
    let active = true
    setLoading(true)
    setError(null)
    sponsorService.getById(id)
      .then((data) => { if (active) setSponsor(data) })
      .catch((err) => { if (active) { setError(err instanceof ApiError ? err.message : 'Não foi possível carregar o patrocinador.'); setSponsor(null) } })
      .finally(() => { if (active) setLoading(false) })
    return () => { active = false }
  }, [id])

  // Exclui e volta para a lista com aviso. O backend recusa se houver itens vinculados.
  async function handleDelete() {
    if (!id || !sponsor) return
    setActionError(null)
    setDeleting(true)
    try {
      await sponsorService.delete(id)
      navigate('/patrocinadores', { state: { success: `Patrocinador ${sponsor.name} excluído com sucesso!` } })
    } catch (err) {
      setActionError(err instanceof ApiError ? err.message : 'Não foi possível excluir o patrocinador.')
      setDeleting(false)
      setConfirmingDelete(false)
    }
  }

  if (loading) {
    return <><Breadcrumb items={['Patrocinadores', 'Detalhes do patrocinador']} /><EmptyState icon={<HandHeart size={25} />} title="Carregando patrocinador..." /></>
  }
  if (error || !sponsor) {
    return (
      <>
        <Breadcrumb items={['Patrocinadores', 'Detalhes do patrocinador']} />
        <EmptyState icon={<HandHeart size={25} />} title="Patrocinador não encontrado." description={error ?? 'O patrocinador solicitado não existe ou foi removido.'} action={<Link className="button button-primary" to="/patrocinadores">Voltar para a lista</Link>} />
      </>
    )
  }

  return (
    <>
      <Breadcrumb items={['Patrocinadores', sponsor.name]} />

      <section className="detail-head">
        <div className="student-avatar-large"><HandHeart size={27} /></div>
        <div>
          <span className="eyebrow">Patrocinador</span>
          <h1>{sponsor.name}</h1>
        </div>
        <div className="detail-actions">
          <Link className="button button-secondary" to={`/patrocinadores/${sponsor.id}/editar`}><Pencil size={18} />Editar</Link>
          <Button variant="ghost" onClick={() => setConfirmingDelete(true)}>
            <Trash2 size={18} />Excluir
          </Button>
        </div>
      </section>

      {successMessage && <SuccessText onClose={() => setSuccessMessage(null)}>{successMessage}</SuccessText>}
      {actionError && <ErrorText onClose={() => setActionError(null)}>{actionError}</ErrorText>}

      {confirmingDelete && (
        <section className="card detail-card" style={{ marginBottom: '1rem' }}>
          <h2>Excluir patrocinador</h2>
          <p>Tem certeza que deseja excluir <strong>{sponsor.name}</strong>? Esta ação não pode ser desfeita.</p>
          <div className="form-actions">
            <Button variant="secondary" onClick={() => setConfirmingDelete(false)} disabled={deleting}><X size={18} />Cancelar</Button>
            <Button variant="ghost" onClick={handleDelete} disabled={deleting}><Trash2 size={18} />{deleting ? 'Excluindo...' : 'Confirmar exclusão'}</Button>
          </div>
        </section>
      )}

      <section className="detail-grid">
        <section className="card detail-card">
          <h2>Informações do patrocinador</h2>
          <dl className="detail-list">
            <div><dt>CNPJ</dt><dd>{formatarCnpj(sponsor.cnpj)}</dd></div>
            <div><dt>Responsável</dt><dd>{sponsor.contactName || '—'}</dd></div>
            <div><dt>Telefone</dt><dd>{sponsor.phone || '—'}</dd></div>
            <div><dt>E-mail</dt><dd>{sponsor.email || '—'}</dd></div>
            <div className="detail-list-wide"><dt>Endereço</dt><dd>{sponsor.address || '—'}</dd></div>
            <div className="detail-list-wide"><dt>Observações</dt><dd>{sponsor.notes || '—'}</dd></div>
          </dl>
        </section>
      </section>
    </>
  )
}
