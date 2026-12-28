import { Archive, ArchiveRestore, ArrowLeft, ChevronDown, Eye, PackagePlus, Pencil, Plus, Save, Search, Trash2, Wrench, X, AlertCircle } from 'lucide-react'
import { useCallback, useEffect, useState } from 'react'
import type { FormEvent } from 'react'
import { Link, useNavigate, useParams } from 'react-router-dom'
import { Breadcrumb, Button, DataTable, EmptyState, ErrorText, Field, FormSection, PageHeader, StatusBadge, SuccessText } from '../../components/common'
import { useFlashMessage } from '../../hooks/useFlashMessage'
import { StatCard } from '../../components/dashboard/StatCard'
import { assetService, sponsorService, ApiError } from '../../services'
import type { Asset, AssetCondition, AssetInput, AssetStatus, AssetSummary, Sponsor, StatusTone } from '../../types'

// --- Mapas de valor do enum (backend) -> rotulo legivel (PT-BR) para exibicao ---
const CONDITION_LABELS: Record<AssetCondition, string> = {
  NOVO: 'Novo',
  BOM: 'Bom',
  REGULAR: 'Regular',
  NECESSITA_MANUTENCAO: 'Necessita manutenção',
  DANIFICADO: 'Danificado',
  INUTILIZADO: 'Inutilizado',
}

const STATUS_LABELS: Record<AssetStatus, string> = {
  DISPONIVEL: 'Disponível',
  EM_USO: 'Em uso',
  EMPRESTADO: 'Emprestado',
  EM_MANUTENCAO: 'Em manutenção',
  BAIXADO: 'Baixado',
}

// Cor (tom) do selo de situacao, reaproveitando o componente StatusBadge.
const STATUS_TONES: Record<AssetStatus, StatusTone> = {
  DISPONIVEL: 'success',
  EM_USO: 'info',
  EMPRESTADO: 'warning',
  EM_MANUTENCAO: 'warning',
  BAIXADO: 'danger',
}

// Lista de patrimonio ativo (padrao) ou, com archived, a tela de itens arquivados.
export function AssetsList({ archived = false }: { archived?: boolean } = {}) {
  const flashMessage = useFlashMessage()
  const [successMessage, setSuccessMessage] = useState<string | null>(flashMessage)
  const [actionError, setActionError] = useState<string | null>(null)
  const [toDelete, setToDelete] = useState<Asset | null>(null)
  const [deleting, setDeleting] = useState(false)
  const [assets, setAssets] = useState<Asset[]>([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState<string | null>(null)

  // Filtros e paginacao controlados.
  const [search, setSearch] = useState('')
  const [statusFilter, setStatusFilter] = useState<'' | AssetStatus>('')
  const [conditionFilter, setConditionFilter] = useState<'' | AssetCondition>('')
  const [categoryFilter, setCategoryFilter] = useState('')
  const [page, setPage] = useState(0)
  const [totalPages, setTotalPages] = useState(0)
  const [totalElements, setTotalElements] = useState(0)

  // Exclui o item confirmado e recarrega a lista (volta uma pagina se era o ultimo da pagina).
  async function handleDelete() {
    if (!toDelete) return
    setDeleting(true)
    setActionError(null)
    setSuccessMessage(null)
    try {
      await assetService.delete(toDelete.id)
      setSuccessMessage(`Item ${toDelete.name} excluído com sucesso!`)
      setToDelete(null)
      if (assets.length === 1 && page > 0) setPage(page - 1)
      else await fetchAssets()
    } catch (err) {
      setActionError(err instanceof ApiError ? err.message : 'Não foi possível excluir o item.')
      setToDelete(null)
    } finally {
      setDeleting(false)
    }
  }

  // Arquiva ou desarquiva o item (reversivel, sem confirmacao) e recarrega a lista.
  async function handleArchiveChange(asset: Asset, archive: boolean) {
    setActionError(null)
    setSuccessMessage(null)
    try {
      await assetService.archive(asset.id, archive)
      setSuccessMessage(archive ? `Item ${asset.name} arquivado com sucesso!` : `Item ${asset.name} desarquivado com sucesso!`)
      if (assets.length === 1 && page > 0) setPage(page - 1)
      else await fetchAssets()
    } catch (err) {
      const fallback = archive ? 'Não foi possível arquivar o item.' : 'Não foi possível desarquivar o item.'
      setActionError(err instanceof ApiError ? err.message : fallback)
    }
  }

  // Resumo real (do backend) para os cards de estatistica.
  const [summary, setSummary] = useState<AssetSummary | null>(null)

  const size = 20

  // Busca os itens no backend com os filtros atuais.
  const fetchAssets = useCallback(async () => {
    setLoading(true)
    setError(null)
    try {
      const result = await assetService.list({
        search: search.trim() || undefined,
        status: statusFilter || undefined,
        condition: conditionFilter || undefined,
        category: categoryFilter || undefined,
        archived: archived ? 'true' : 'false',
        page,
        size,
      })
      setAssets(result.content)
      setTotalPages(result.totalPages)
      setTotalElements(result.totalElements)
    } catch (err) {
      const message = err instanceof ApiError ? err.message : 'Não foi possível carregar os itens.'
      setError(message)
      setAssets([])
    } finally {
      setLoading(false)
    }
  }, [search, statusFilter, conditionFilter, categoryFilter, archived, page])

  // Busca o resumo real (totais globais, nao so da pagina atual).
  const fetchSummary = useCallback(async () => {
    try {
      setSummary(await assetService.summary())
    } catch {
      setSummary(null)
    }
  }, [])

  // Recarrega itens quando filtro/pagina mudam; e o resumo junto.
  useEffect(() => {
    fetchAssets()
  }, [fetchAssets])

  useEffect(() => {
    fetchSummary()
  }, [fetchSummary])

  // Estatisticas dos cards: usam o resumo REAL do backend (totais globais).
  // Enquanto o resumo nao chega, mostra 0.
  const stats = {
    total: summary?.total ?? totalElements,
    available: summary?.available ?? 0,
    inUse: summary?.inUse ?? 0,
    maintenance: summary?.maintenance ?? 0,
    damaged: summary?.damaged ?? 0,
  }

  // Dispara a busca ao enviar o formulario de pesquisa, voltando para a pagina 0.
  function handleSearchSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    setPage(0)
    fetchAssets()
  }

  return (
    <>
      <PageHeader
        title={archived ? 'Patrimônio arquivado' : 'Patrimônio'}
        description={archived ? 'Itens arquivados. Eles não aparecem na lista de patrimônio ativo.' : 'Controle equipamentos e bens da AERA.'}
        action={archived
          ? <Link className="button button-secondary" to="/patrimonio"><ArrowLeft size={18} />Voltar para patrimônio</Link>
          : (
            <div style={{ display: 'flex', gap: 10 }}>
              <Link className="button button-secondary" to="/patrimonio/arquivados"><Archive size={18} />Ver itens arquivados</Link>
              <Link className="button button-primary" to="/patrimonio/novo"><Plus size={18} />Cadastrar item</Link>
            </div>
          )}
      />

      {successMessage && <SuccessText onClose={() => setSuccessMessage(null)}>{successMessage}</SuccessText>}
      {actionError && <ErrorText onClose={() => setActionError(null)}>{actionError}</ErrorText>}
      {toDelete && (
        <section className="card detail-card" style={{ marginBottom: '1rem', minHeight: 0 }}>
          <h2>Excluir item</h2>
          <p>Tem certeza que deseja excluir o item <strong>{toDelete.name}</strong> ({toDelete.code})?</p>
          <div className="form-actions">
            <Button variant="secondary" onClick={() => setToDelete(null)} disabled={deleting}><X size={18} />Cancelar</Button>
            <Button variant="ghost" onClick={handleDelete} disabled={deleting}><Trash2 size={18} />{deleting ? 'Excluindo...' : 'Confirmar exclusão'}</Button>
          </div>
        </section>
      )}

      {!archived && (
      <section className="stats-grid asset-stats">
        <StatCard label="Total de itens" value={String(stats.total)} icon={<Archive size={22} />} />
        <StatCard label="Disponíveis" value={String(stats.available)} icon={<PackagePlus size={22} />} accent="teal" />
        <StatCard label="Em uso" value={String(stats.inUse)} icon={<Wrench size={22} />} accent="orange" />
        <StatCard label="Em manutenção" value={String(stats.maintenance)} icon={<Wrench size={22} />} accent="navy" />
        <StatCard label="Danificados" value={String(stats.damaged)} icon={<Wrench size={22} />} accent="navy" />
      </section>
      )}

      <section className="card list-card">
        <div className="toolbar">
          <form className="search-input" onSubmit={handleSearchSubmit} style={{ display: 'flex', alignItems: 'center' }}>
            <Search size={18} />
            <input
              aria-label="Buscar por código ou nome do item"
              placeholder="Buscar por código ou nome do item"
              value={search}
              onChange={(e) => setSearch(e.target.value)}
            />
          </form>
          <div className="toolbar-filters">
            <label className="compact-select">
              <select value={categoryFilter} onChange={(e) => { setCategoryFilter(e.target.value); setPage(0) }}>
                <option value="">Categoria (todas)</option>
                {CATEGORY_OPTIONS.map((option) => (
                  <option key={option} value={option}>{option}</option>
                ))}
              </select>
              <ChevronDown size={15} />
            </label>
            <label className="compact-select">
              <select value={statusFilter} onChange={(e) => { setStatusFilter(e.target.value as '' | AssetStatus); setPage(0) }}>
                <option value="">Situação (todas)</option>
                {(Object.keys(STATUS_LABELS) as AssetStatus[]).map((value) => (
                  <option key={value} value={value}>{STATUS_LABELS[value]}</option>
                ))}
              </select>
              <ChevronDown size={15} />
            </label>
            <label className="compact-select">
              <select value={conditionFilter} onChange={(e) => { setConditionFilter(e.target.value as '' | AssetCondition); setPage(0) }}>
                <option value="">Estado (todos)</option>
                {(Object.keys(CONDITION_LABELS) as AssetCondition[]).map((value) => (
                  <option key={value} value={value}>{CONDITION_LABELS[value]}</option>
                ))}
              </select>
              <ChevronDown size={15} />
            </label>
          </div>
        </div>

        <DataTable
          columns={['Código', 'Item', 'Categoria', 'Quantidade', 'Localização', 'Patrocinador', 'Estado', 'Situação', 'Ações']}
          empty={
            loading ? (
              <EmptyState icon={<Archive size={25} />} title="Carregando itens..." />
            ) : error ? (
              <EmptyState icon={<Archive size={25} />} title="Erro ao carregar." description={error} action={<Button variant="secondary" onClick={() => fetchAssets()}>Tentar novamente</Button>} />
            ) : archived ? (
              <EmptyState icon={<Archive size={25} />} title="Nenhum item arquivado." description="Itens arquivados aparecem aqui e podem ser desarquivados a qualquer momento." />
            ) : (
              <EmptyState icon={<Archive size={25} />} title="Nenhum item cadastrado." description="Cadastre o primeiro item para acompanhar o patrimônio." action={<Link className="button button-primary" to="/patrimonio/novo"><Plus size={17} />Cadastrar primeiro item</Link>} />
            )
          }
        >
          {!loading && !error && assets.length > 0
            ? assets.map((asset) => (
                <tr key={asset.id}>
                  <td>{asset.code}</td>
                  <td>{asset.name}</td>
                  <td>{asset.category}</td>
                  <td>{asset.quantity} {asset.unit}</td>
                  <td>{asset.location || '—'}</td>
                  <td>{asset.sponsorName || '—'}</td>
                  <td>{CONDITION_LABELS[asset.condition]}</td>
                  <td><StatusBadge tone={STATUS_TONES[asset.status]}>{STATUS_LABELS[asset.status]}</StatusBadge></td>
                  <td>
                    <Link className="icon-button" to={`/patrimonio/${asset.id}`} aria-label={`Ver detalhes de ${asset.name}`}><Eye size={18} /></Link>
                    <Link className="icon-button" to={`/patrimonio/${asset.id}/editar`} aria-label={`Editar ${asset.name}`}><Pencil size={18} /></Link>
                    {archived
                      ? <button className="icon-button" type="button" aria-label={`Desarquivar ${asset.name}`} title="Desarquivar" onClick={() => handleArchiveChange(asset, false)}><ArchiveRestore size={18} /></button>
                      : <button className="icon-button" type="button" aria-label={`Arquivar ${asset.name}`} title="Arquivar" onClick={() => handleArchiveChange(asset, true)}><Archive size={18} /></button>}
                    <button className="icon-button" type="button" aria-label={`Excluir ${asset.name}`} onClick={() => setToDelete(asset)}><Trash2 size={18} /></button>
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

// --- Mapas de rotulo (PT-BR exibido na tela) -> valor do enum esperado pelo backend ---
const CONDITION_OPTIONS: { label: string; value: AssetCondition }[] = [
  { label: 'Novo', value: 'NOVO' },
  { label: 'Bom', value: 'BOM' },
  { label: 'Regular', value: 'REGULAR' },
  { label: 'Necessita manutenção', value: 'NECESSITA_MANUTENCAO' },
  { label: 'Danificado', value: 'DANIFICADO' },
  { label: 'Inutilizado', value: 'INUTILIZADO' },
]

const STATUS_OPTIONS: { label: string; value: AssetStatus }[] = [
  { label: 'Disponível', value: 'DISPONIVEL' },
  { label: 'Em uso', value: 'EM_USO' },
  { label: 'Emprestado', value: 'EMPRESTADO' },
  { label: 'Em manutenção', value: 'EM_MANUTENCAO' },
  { label: 'Baixado', value: 'BAIXADO' },
]

const CATEGORY_OPTIONS = ['Equipamento esportivo', 'Móvel', 'Eletrônico', 'Ferramenta', 'Outro']
const UNIT_OPTIONS = ['Unidade', 'Kit', 'Par', 'Conjunto']

// Mascara do valor de aquisicao: aceita inteiro ou decimal digitado com ',' ou '.',
// com no maximo 2 casas decimais. Exibe milhar com '.' e decimal com ','.
function mascararValor(raw: string): string {
  const limpo = raw.replace(/[^\d.,]/g, '')
  const ultimo = Math.max(limpo.lastIndexOf(','), limpo.lastIndexOf('.'))
  let inteiro = limpo
  let decimal: string | null = null
  if (ultimo >= 0 && limpo.length - ultimo - 1 <= 2) {
    inteiro = limpo.slice(0, ultimo)
    decimal = limpo.slice(ultimo + 1)
  }
  inteiro = inteiro.replace(/[.,]/g, '').replace(/^0+(?=\d)/, '').slice(0, 13)
  const milhar = inteiro.replace(/\B(?=(\d{3})+(?!\d))/g, '.')
  if (decimal === null) return milhar
  return `${milhar || '0'},${decimal}`
}

// Converte o valor mascarado (ex.: "1.234,50") para numero. Undefined quando vazio, NaN quando invalido.
function converterValor(valor: string | number | undefined): number | undefined {
  if (valor === undefined || valor === '') return undefined
  if (typeof valor === 'number') return valor
  const numero = Number(valor.replace(/\./g, '').replace(',', '.'))
  return Number.isNaN(numero) ? NaN : numero
}

// Regras de preenchimento do item (espelham o backend). Uma mensagem clara por problema.
function validarItem(dados: { name?: string; description?: string; quantity?: number | string; code?: string; location?: string; notes?: string; acquisitionValue?: number | string; acquisitionDate?: string }): string[] {
  const problemas: string[] = []
  if (!dados.name?.trim()) problemas.push('Nome do item: campo obrigatório. Informe o nome do item.')
  else if (dados.name.trim().length > 60) problemas.push(`Nome do item: máximo de 60 caracteres (você digitou ${dados.name.trim().length}). Reduza o texto.`)
  if (!dados.description?.trim()) problemas.push('Descrição: campo obrigatório. Descreva o item.')
  else if (dados.description.trim().length > 255) problemas.push(`Descrição: máximo de 255 caracteres (você digitou ${dados.description.trim().length}). Reduza o texto.`)
  const quantidade = dados.quantity === '' || dados.quantity == null ? NaN : Number(dados.quantity)
  if (Number.isNaN(quantidade)) problemas.push('Quantidade: campo obrigatório. Informe a quantidade (0 ou mais).')
  else if (!Number.isInteger(quantidade)) problemas.push('Quantidade inválida: informe um número inteiro, sem casas decimais.')
  else if (quantidade < 0) problemas.push('Quantidade inválida: não pode ser negativa.')
  if (dados.acquisitionDate !== undefined && !dados.acquisitionDate) problemas.push('Data de aquisição: campo obrigatório. Informe a data de aquisição do item.')
  if ((dados.code?.trim().length ?? 0) > 40) problemas.push('Código: máximo de 40 caracteres. Reduza o texto ou deixe em branco para gerar automaticamente.')
  if ((dados.location?.trim().length ?? 0) > 20) problemas.push('Localização: máximo de 20 caracteres. Reduza o texto.')
  if ((dados.notes?.trim().length ?? 0) > 255) problemas.push('Observações: máximo de 255 caracteres. Reduza o texto.')
  const valor = converterValor(dados.acquisitionValue)
  if (valor !== undefined && Number.isNaN(valor)) problemas.push('Valor de aquisição inválido: informe um número. Exemplo: 1.234,50.')
  else if (valor !== undefined && valor < 0) problemas.push('Valor de aquisição inválido: não pode ser negativo.')
  else if (valor !== undefined && valor >= 1e13) problemas.push('Valor de aquisição inválido: use no máximo 13 dígitos inteiros. Exemplo: 1.234,50.')
  return problemas
}

// Estado inicial do formulario.
const initialForm = {
  sponsorId: '',
  code: '',
  name: '',
  category: CATEGORY_OPTIONS[0],
  description: '',
  quantity: '1',
  unit: UNIT_OPTIONS[0],
  location: '',
  acquisitionDate: '',
  condition: 'NOVO' as AssetCondition,
  status: 'DISPONIVEL' as AssetStatus,
  acquisitionValue: '',
  notes: '',
}

// Converte o item do backend para o formato do formulario (valor volta para a mascara).
function toForm(asset: Asset): typeof initialForm {
  return {
    code: asset.code,
    name: asset.name,
    category: asset.category,
    description: asset.description ?? '',
    quantity: String(asset.quantity),
    unit: asset.unit,
    location: asset.location ?? '',
    condition: asset.condition,
    status: asset.status,
    acquisitionDate: asset.acquisitionDate ?? '',
    acquisitionValue: asset.acquisitionValue != null ? mascararValor(String(asset.acquisitionValue)) : '',
    notes: asset.notes ?? '',
    sponsorId: asset.sponsorId ?? '',
  }
}

// Cadastro (/patrimonio/novo) e edicao (/patrimonio/:id/editar) compartilham o mesmo formulario.
export function AssetForm() {
  const { id } = useParams<{ id: string }>()
  const isEdit = Boolean(id)
  const navigate = useNavigate()
  const [form, setForm] = useState(initialForm)
  // Patrocinador salvo no item (edicao): so e enviado ao backend se o usuario trocar.
  const [initialSponsorId, setInitialSponsorId] = useState('')
  const [currentSponsor, setCurrentSponsor] = useState<{ id: string; name: string } | null>(null)
  const [sponsors, setSponsors] = useState<Sponsor[]>([])
  const [sponsorsError, setSponsorsError] = useState<string | null>(null)
  const [loading, setLoading] = useState(isEdit)
  const [loadError, setLoadError] = useState<string | null>(null)
  const [saving, setSaving] = useState(false)
  const [error, setError] = useState<string | null>(null)

  useEffect(() => {
    if (!id) return
    let active = true
    assetService.getById(id)
      .then((asset) => {
        if (!active) return
        setForm(toForm(asset))
        setInitialSponsorId(asset.sponsorId ?? '')
        setCurrentSponsor(asset.sponsorId ? { id: asset.sponsorId, name: asset.sponsorName ?? 'Patrocinador atual' } : null)
      })
      .catch((err) => { if (active) setLoadError(err instanceof ApiError ? err.message : 'Não foi possível carregar o item.') })
      .finally(() => { if (active) setLoading(false) })
    return () => { active = false }
  }, [id])

  // Lista de patrocinadores para o campo de doador (ate 100; o formulario nao pagina).
  useEffect(() => {
    sponsorService.list({ size: 100 })
      .then((result) => setSponsors(result.content))
      .catch((err) => {
        setSponsors([])
        setSponsorsError(err instanceof ApiError ? `Não foi possível carregar os patrocinadores: ${err.message}` : 'Não foi possível carregar a lista de patrocinadores. Recarregue a página para tentar de novo.')
      })
  }, [])

  // Atualiza um campo do formulario de forma generica.
  function updateField<K extends keyof typeof initialForm>(key: K, value: (typeof initialForm)[K]) {
    setForm((prev) => ({ ...prev, [key]: value }))
  }

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    setError(null)

    // Validacao dos campos obrigatorios ANTES de enviar ao backend.
    // Monta uma lista com o que estiver faltando para exibir uma mensagem clara.
    const problemas = validarItem({ name: form.name, description: form.description, quantity: form.quantity, code: form.code, location: form.location, notes: form.notes, acquisitionValue: form.acquisitionValue, acquisitionDate: form.acquisitionDate })
    if (problemas.length > 0) {
      setError(problemas.join('\n'))
      window.scrollTo({ top: 0, behavior: 'smooth' })
      return // interrompe: nao envia ao backend
    }
    const quantidade = Number(form.quantity)

    setSaving(true)

    // Monta o payload no formato que o backend espera (AssetInput).
    // Campos opcionais vazios viram undefined para nao enviar strings vazias.
    const payload: AssetInput = {
      code: form.code.trim(),
      name: form.name.trim(),
      category: form.category,
      quantity: quantidade,
      unit: form.unit,
      location: form.location.trim() || undefined,
      condition: form.condition,
      status: form.status,
      acquisitionDate: form.acquisitionDate,
      acquisitionValue: converterValor(form.acquisitionValue),
      notes: form.notes.trim() || undefined,
      description: form.description.trim(),
      sponsorId: form.sponsorId || undefined,
    }

    try {
      if (isEdit && id) {
        // PATCH: o codigo nao e editavel; campos opcionais vazios limpam o valor salvo.
        await assetService.update(id, {
          name: payload.name,
          description: payload.description,
          category: payload.category,
          quantity: payload.quantity,
          unit: payload.unit,
          location: payload.location ?? '',
          condition: payload.condition,
          status: payload.status,
          acquisitionDate: payload.acquisitionDate,
          acquisitionValue: payload.acquisitionValue,
          notes: payload.notes ?? '',
          // Vazio remove o vinculo; so envia se o usuario trocou o patrocinador.
          sponsorId: form.sponsorId !== initialSponsorId ? form.sponsorId : undefined,
        })
        navigate(`/patrimonio/${id}`, { state: { success: `Alterações do item ${payload.name} salvas com sucesso!` } })
      } else {
        await assetService.create(payload)
        // Deu certo: volta para a lista de patrimonio com aviso de sucesso.
        navigate('/patrimonio', { state: { success: `Item ${payload.name} cadastrado com sucesso!` } })
      }
    } catch (err) {
      // Mostra a mensagem amigavel vinda do backend (campo "message").
      const message = err instanceof ApiError ? err.message : 'Não foi possível salvar o item. Tente novamente.'
      setError(message)
      window.scrollTo({ top: 0, behavior: 'smooth' })
    } finally {
      setSaving(false)
    }
  }

  const title = isEdit ? 'Editar item' : 'Cadastrar item'

  if (loading) {
    return <><Breadcrumb items={['Patrimônio', title]} /><EmptyState icon={<Archive size={25} />} title="Carregando item..." /></>
  }
  if (loadError) {
    return (
      <>
        <Breadcrumb items={['Patrimônio', title]} />
        <EmptyState icon={<Archive size={25} />} title="Item não encontrado." description={loadError} action={<Link className="button button-primary" to="/patrimonio">Voltar para a lista</Link>} />
      </>
    )
  }

  return (
    <>
      <Breadcrumb items={['Patrimônio', title]} />
      <PageHeader title={title} description={isEdit ? 'Altere as informações e salve.' : 'Adicione um equipamento ou bem ao patrimônio da AERA.'} />
      {error && <ErrorText onClose={() => setError(null)}>{error}</ErrorText>}
      <form onSubmit={handleSubmit} className="form-card" noValidate>
        <FormSection title="Identificação" description="Informações básicas para identificar o item.">
          <Field label="Código do patrimônio">
            <input
              disabled={isEdit}
              placeholder="Ex.: PAT-0001 (Se deixar vazio o código sera geradoa automaticamente)"
              value={form.code}
              onChange={(e) => updateField('code', e.target.value)}
            />
          </Field>
          <Field label="Nome do item" required>
            <input
              maxLength={60}
              value={form.name}
              onChange={(e) => updateField('name', e.target.value)}
            />
          </Field>
          <label className="field">
            <span>Categoria</span>
            <select value={form.category} onChange={(e) => updateField('category', e.target.value)}>
              {CATEGORY_OPTIONS.map((option) => (
                <option key={option} value={option}>{option}</option>
              ))}
            </select>
            {sponsorsError && <small role="alert" style={{ color: '#c0392b', fontWeight: 600 }}>{sponsorsError}</small>}
          </label>
          <Field label="Descrição" required wide>
            <textarea
              rows={4}
              maxLength={255}
              placeholder="Descreva o item, suas características ou especificações."
              value={form.description}
              onChange={(e) => updateField('description', e.target.value)}
            />
          </Field>
        </FormSection>

        <FormSection title="Controle" description="Informações para acompanhamento do bem.">
          <Field label="Quantidade" required>
            <input
              type="number"
              min="0"
              value={form.quantity}
              onChange={(e) => updateField('quantity', e.target.value)}
            />
          </Field>
          <label className="field">
            <span>Unidade</span>
            <select value={form.unit} onChange={(e) => updateField('unit', e.target.value)}>
              {UNIT_OPTIONS.map((option) => (
                <option key={option} value={option}>{option}</option>
              ))}
            </select>
          </label>
          <Field label="Localização">
            <input
              maxLength={20}
              value={form.location}
              onChange={(e) => updateField('location', e.target.value)}
            />
          </Field>
          <Field label="Data de aquisição" required>
            <input
              type="date"
              value={form.acquisitionDate}
              onChange={(e) => updateField('acquisitionDate', e.target.value)}
            />
          </Field>
        </FormSection>

        <FormSection title="Estado e situação">
          <label className="field">
            <span>Estado de conservação</span>
            <select value={form.condition} onChange={(e) => updateField('condition', e.target.value as AssetCondition)}>
              {CONDITION_OPTIONS.map((option) => (
                <option key={option.value} value={option.value}>{option.label}</option>
              ))}
            </select>
          </label>
          <label className="field">
            <span>Situação</span>
            <select value={form.status} onChange={(e) => updateField('status', e.target.value as AssetStatus)}>
              {STATUS_OPTIONS.map((option) => (
                <option key={option.value} value={option.value}>{option.label}</option>
              ))}
            </select>
          </label>
        </FormSection>

        <FormSection title="Informações adicionais">
          <Field label="Valor de aquisição">
            <input
              type="text"
              inputMode="decimal"
              placeholder="0,00"
              value={form.acquisitionValue}
              onChange={(e) => updateField('acquisitionValue', mascararValor(e.target.value))}
            />
          </Field>
          <label className="field">
            <span>Patrocinador (doador)</span>
            <select value={form.sponsorId} onChange={(e) => updateField('sponsorId', e.target.value)}>
              <option value="">Nenhum</option>
              {currentSponsor && !sponsors.some((s) => s.id === currentSponsor.id) && (
                <option value={currentSponsor.id}>{currentSponsor.name}</option>
              )}
              {sponsors.map((sponsor) => (
                <option key={sponsor.id} value={sponsor.id}>{sponsor.name}</option>
              ))}
            </select>
          </label>
          <Field label="Observações" wide>
            <textarea
              rows={4}
              maxLength={255}
              placeholder="Inclua observações relevantes sobre o item."
              value={form.notes}
              onChange={(e) => updateField('notes', e.target.value)}
            />
          </Field>
        </FormSection>

        <div className="form-actions">
          <Link className="button button-secondary" to={isEdit && id ? `/patrimonio/${id}` : '/patrimonio'}>Cancelar</Link>
          <Button type="submit" disabled={saving}>
            <PackagePlus size={18} />
            {saving ? 'Salvando...' : isEdit ? 'Salvar alterações' : 'Salvar item'}
          </Button>
        </div>
      </form>
    </>
  )
}

export function AssetDetails() {
  const { id } = useParams<{ id: string }>()
  const navigate = useNavigate()

  const [asset, setAsset] = useState<Asset | null>(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState<string | null>(null)

  // Modos da tela e estados das acoes.
  const [saving, setSaving] = useState(false)
  const [actionError, setActionError] = useState<string | null>(null)
  const flashMessage = useFlashMessage()
  const [successMessage, setSuccessMessage] = useState<string | null>(flashMessage)

  const [changingStatus, setChangingStatus] = useState(false)
  const [newStatus, setNewStatus] = useState<AssetStatus>('DISPONIVEL')

  const [confirmingDelete, setConfirmingDelete] = useState(false)
  const [deleting, setDeleting] = useState(false)

  // Arquiva ou desarquiva o item (reversivel, sem confirmacao) e volta para a lista com aviso.
  async function handleArchiveChange() {
    if (!id || !asset) return
    const archive = !asset.archived
    setActionError(null)
    setSaving(true)
    try {
      await assetService.archive(id, archive)
      navigate('/patrimonio', { state: { success: archive ? `Item ${asset.name} arquivado com sucesso!` : `Item ${asset.name} desarquivado com sucesso!` } })
    } catch (err) {
      const fallback = archive ? 'Não foi possível arquivar o item.' : 'Não foi possível desarquivar o item.'
      setActionError(err instanceof ApiError ? err.message : fallback)
      setSaving(false)
    }
  }

  // Busca o item pelo id da URL.
  const fetchAsset = useCallback(async () => {
    if (!id) return
    setLoading(true)
    setError(null)
    try {
      const data = await assetService.getById(id)
      setAsset(data)
      setNewStatus(data.status)
    } catch (err) {
      const message = err instanceof ApiError ? err.message : 'Não foi possível carregar o item.'
      setError(message)
      setAsset(null)
    } finally {
      setLoading(false)
    }
  }, [id])

  useEffect(() => {
    fetchAsset()
  }, [fetchAsset])

  // Altera apenas a situacao (PATCH so com o campo status).
  async function handleStatusChange() {
    if (!id) return
    setActionError(null)
    setSaving(true)
    try {
      const updated = await assetService.update(id, { status: newStatus })
      setAsset(updated)
      setChangingStatus(false)
    } catch (err) {
      const message = err instanceof ApiError ? err.message : 'Não foi possível alterar a situação.'
      setActionError(message)
    } finally {
      setSaving(false)
    }
  }

  // Exclui o item e volta para a lista.
  async function handleDelete() {
    if (!id) return
    setActionError(null)
    setDeleting(true)
    try {
      await assetService.delete(id)
      navigate('/patrimonio')
    } catch (err) {
      const message = err instanceof ApiError ? err.message : 'Não foi possível excluir o item.'
      setActionError(message)
      setDeleting(false)
      setConfirmingDelete(false)
    }
  }

  if (loading) {
    return (
      <>
        <Breadcrumb items={['Patrimônio', 'Detalhes do item']} />
        <EmptyState icon={<Archive size={25} />} title="Carregando item..." />
      </>
    )
  }

  if (error || !asset) {
    return (
      <>
        <Breadcrumb items={['Patrimônio', 'Detalhes do item']} />
        <EmptyState
          icon={<Archive size={25} />}
          title="Item não encontrado."
          description={error ?? 'O item solicitado não existe ou foi removido.'}
          action={<Link className="button button-primary" to="/patrimonio">Voltar para a lista</Link>}
        />
      </>
    )
  }

  return (
    <>
      <Breadcrumb items={['Patrimônio', asset.name]} />

      <section className="detail-head">
        <div className="student-avatar-large"><Archive size={27} /></div>
        <div>
          <span className="eyebrow">Patrimônio · {asset.code}</span>
          <h1>{asset.name}</h1>
          <p>
            <StatusBadge tone={STATUS_TONES[asset.status]}>{STATUS_LABELS[asset.status]}</StatusBadge>
            {asset.archived && <> <StatusBadge tone="neutral">Arquivado</StatusBadge></>}
          </p>
        </div>
        <div className="detail-actions">
          <Button variant="secondary" onClick={() => { setChangingStatus(true); setNewStatus(asset.status) }}>
            <ChevronDown size={18} />Alterar situação
          </Button>
          <Link className="button button-secondary" to={`/patrimonio/${asset.id}/editar`}><Pencil size={18} />Editar item</Link>
          <Button variant="secondary" onClick={handleArchiveChange} disabled={saving}>
            {asset.archived ? <><ArchiveRestore size={18} />Desarquivar</> : <><Archive size={18} />Arquivar</>}
          </Button>
          <Button variant="ghost" onClick={() => setConfirmingDelete(true)}>
            <Trash2 size={18} />Excluir
          </Button>
        </div>
      </section>

      {successMessage && <SuccessText onClose={() => setSuccessMessage(null)}>{successMessage}</SuccessText>}
      {actionError && <ErrorText onClose={() => setActionError(null)}>{actionError}</ErrorText>}

      {/* Dialogo: alterar situacao */}
      {changingStatus && (
        <section className="card detail-card" style={{ marginBottom: '1rem' }}>
          <h2>Alterar situação</h2>
          <label className="field">
            <span>Nova situação</span>
            <select value={newStatus} onChange={(e) => setNewStatus(e.target.value as AssetStatus)}>
              {(Object.keys(STATUS_LABELS) as AssetStatus[]).map((value) => (
                <option key={value} value={value}>{STATUS_LABELS[value]}</option>
              ))}
            </select>
          </label>
          <div className="form-actions">
            <Button variant="secondary" onClick={() => setChangingStatus(false)} disabled={saving}><X size={18} />Cancelar</Button>
            <Button onClick={handleStatusChange} disabled={saving}><Save size={18} />{saving ? 'Salvando...' : 'Salvar situação'}</Button>
          </div>
        </section>
      )}

      {/* Dialogo: confirmar exclusao */}
      {confirmingDelete && (
        <section className="card detail-card" style={{ marginBottom: '1rem' }}>
          <h2>Excluir item</h2>
          <p>Tem certeza que deseja excluir <strong>{asset.name}</strong> ({asset.code})? Esta ação não pode ser desfeita.</p>
          <div className="form-actions">
            <Button variant="secondary" onClick={() => setConfirmingDelete(false)} disabled={deleting}><X size={18} />Cancelar</Button>
            <Button variant="ghost" onClick={handleDelete} disabled={deleting}><Trash2 size={18} />{deleting ? 'Excluindo...' : 'Confirmar exclusão'}</Button>
          </div>
        </section>
      )}

        <section className="detail-grid">
          <section className="card detail-card">
            <h2>Informações do item</h2>
            <dl className="detail-list">
              <div><dt>Código</dt><dd>{asset.code}</dd></div>
              <div className="detail-list-wide"><dt>Descrição</dt><dd>{asset.description || '—'}</dd></div>
              <div><dt>Categoria</dt><dd>{asset.category}</dd></div>
              <div><dt>Quantidade</dt><dd>{asset.quantity} {asset.unit}</dd></div>
              <div><dt>Localização</dt><dd>{asset.location || '—'}</dd></div>
              <div><dt>Estado de conservação</dt><dd>{CONDITION_LABELS[asset.condition]}</dd></div>
              <div><dt>Situação</dt><dd><StatusBadge tone={STATUS_TONES[asset.status]}>{STATUS_LABELS[asset.status]}</StatusBadge></dd></div>
              <div><dt>Data de aquisição</dt><dd>{asset.acquisitionDate ?? '—'}</dd></div>
              <div><dt>Valor de aquisição</dt><dd>{asset.acquisitionValue != null ? asset.acquisitionValue.toLocaleString('pt-BR', { style: 'currency', currency: 'BRL' }) : '—'}</dd></div>
              <div><dt>Patrocinador (doador)</dt><dd>{asset.sponsorName || '—'}</dd></div>
              <div className="detail-list-wide"><dt>Observações</dt><dd>{asset.notes || '—'}</dd></div>
            </dl>
          </section>
        </section>
    </>
  )
}
