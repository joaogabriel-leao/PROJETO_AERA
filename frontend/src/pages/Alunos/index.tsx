import { GraduationCap, Eye, Pencil, Plus, Power, Save, Search, Trash2, UserRound, UserRoundPlus, X, ChevronDown } from 'lucide-react'
import { useCallback, useEffect, useState } from 'react'
import type { FormEvent, ReactNode } from 'react'
import { Link, useNavigate, useParams } from 'react-router-dom'
import { Breadcrumb, Button, DataTable, EmptyState, Field, FormSection, PageHeader, StatusBadge, SuccessText } from '../../components/common'
import { useAuth } from '../../hooks/useAuth'
import { useFlashMessage } from '../../hooks/useFlashMessage'
import { studentService, ApiError } from '../../services'
import type { Student, StudentDetail, StudentInput, StudentStatus, StudentUpdateInput } from '../../types'

const STATUS_LABELS: Record<StudentStatus, string> = { ATIVO: 'Ativo', INATIVO: 'Inativo' }
const SEX_OPTIONS = ['Feminino', 'Masculino', 'Prefiro não informar']
const SEX_FILTER_OPTIONS = ['Masculino', 'Feminino']
const RELATIONSHIP_OPTIONS = ['Mãe', 'Pai', 'Responsável legal', 'Outro']
const MODALITY_OPTIONS = ['Surf', 'Bodyboard', 'Stand-up paddle', 'Kitesurf']
const LEVEL_OPTIONS = ['Iniciante', 'Intermediário', 'Avançado']
const PAGE_SIZE = 20

// Campos de texto opcionais do cadastro (nomes iguais aos do backend).
const TEXT_FIELDS = [
  'sex', 'cpf', 'rg', 'address', 'neighborhood', 'city', 'zipCode', 'phone', 'whatsapp', 'email',
  'guardianName', 'guardianCpf', 'guardianPhone', 'guardianWhatsapp', 'relationship',
  'modality', 'level', 'classGroup', 'notes', 'importantInformation',
  'allergies', 'physicalLimitations', 'foodRestrictions', 'disability',
] as const
type TextField = (typeof TEXT_FIELDS)[number]

type FormState = Record<TextField, string> & { fullName: string; birthDate: string; startDate: string; status: StudentStatus }

const emptyForm: FormState = {
  fullName: '', birthDate: '', startDate: '', status: 'ATIVO',
  ...(Object.fromEntries(TEXT_FIELDS.map((field) => [field, ''])) as Record<TextField, string>),
}

// Campos numericos: o estado guarda so os digitos; a tela mostra a mascara.
const NUMERIC_FIELDS = {
  phone: { digits: 11, mask: '(##) #####-####', label: 'Telefone de contato' },
  whatsapp: { digits: 11, mask: '(##) #####-####', label: 'WhatsApp' },
  guardianPhone: { digits: 11, mask: '(##) #####-####', label: 'Telefone do responsável' },
  guardianWhatsapp: { digits: 11, mask: '(##) #####-####', label: 'WhatsApp do responsável' },
  cpf: { digits: 11, mask: '###.###.###-##', label: 'CPF' },
  guardianCpf: { digits: 11, mask: '###.###.###-##', label: 'CPF do responsável' },
  zipCode: { digits: 8, mask: '#####-###', label: 'CEP' },
} as const
type NumericField = keyof typeof NUMERIC_FIELDS

function applyMask(value: string, mask: string) {
  let out = ''
  let i = 0
  for (const ch of mask) {
    if (i >= value.length) break
    if (ch === '#') out += value[i++]
    else out += ch
  }
  return out
}

const todayIso = () => new Date().toISOString().slice(0, 10)

// Datas civis chegam como yyyy-MM-dd; formatar por texto evita deslocamento de fuso.
function formatDate(value?: string | null) {
  if (!value) return '—'
  const [year, month, day] = value.slice(0, 10).split('-')
  return `${day}/${month}/${year}`
}

function isMinor(birthDate: string) {
  return Boolean(birthDate) && birthDate <= todayIso() && calculateAge(birthDate) < 18
}

function calculateAge(birthDate: string) {
  const [year, month, day] = birthDate.split('-').map(Number)
  const now = new Date()
  let age = now.getFullYear() - year
  if (now.getMonth() + 1 < month || (now.getMonth() + 1 === month && now.getDate() < day)) age -= 1
  return age
}

// Regras de preenchimento (espelham o backend). Retorna uma mensagem clara por problema.
function validateForm(form: FormState): string[] {
  const problems: string[] = []
  if (!form.fullName.trim()) problems.push('Nome completo: campo obrigatório. Informe o nome do aluno.')
  if (!form.birthDate) problems.push('Data de nascimento: campo obrigatório. Informe a data de nascimento do aluno.')
  else if (form.birthDate > todayIso()) problems.push('Data de nascimento inválida: a data não pode estar no futuro.')
  if (!form.sex.trim()) problems.push('Sexo: campo obrigatório. Selecione uma das opções.')
  if (!form.phone.trim()) problems.push('Telefone de contato: campo obrigatório na seção "Contato". Informe um telefone para contato com o aluno.')
  for (const field of Object.keys(NUMERIC_FIELDS) as NumericField[]) {
    const { digits, label } = NUMERIC_FIELDS[field]
    const value = form[field]
    if (value && value.length !== digits) {
      problems.push(`${label} inválido: informe exatamente ${digits} números (você digitou ${value.length}).`)
    }
  }
  const limited: [TextField, string, number][] = [['address', 'Endereço', 60], ['neighborhood', 'Bairro', 20], ['city', 'Cidade', 20], ['guardianName', 'Nome do responsável', 60], ['classGroup', 'Turma', 25]]
  const limits255: [TextField, string][] = [['notes', 'Observações'], ['importantInformation', 'Informações importantes'], ['allergies', 'Alergias'], ['physicalLimitations', 'Limitações físicas'], ['foodRestrictions', 'Intolerâncias e restrições alimentares'], ['disability', 'Deficiência']]
  if (form.fullName.trim().length > 65) problems.push(`Nome completo: máximo de 65 caracteres (você digitou ${form.fullName.trim().length}). Reduza o texto.`)
  for (const [field, label] of limits255) {
    if (form[field].trim().length > 255) problems.push(`${label}: máximo de 255 caracteres (você digitou ${form[field].trim().length}). Reduza o texto.`)
  }
  for (const [field, label, max] of limited) {
    if (form[field].trim().length > max) problems.push(`${label}: máximo de ${max} caracteres (você digitou ${form[field].trim().length}). Reduza o texto.`)
  }
  if (form.rg && !/^\d{6,10}[0-9X]$/.test(form.rg)) problems.push(`RG inválido: informe de 7 a 11 caracteres, apenas números (o último pode ser X). Você digitou ${form.rg.length}.`)
  if (isMinor(form.birthDate)) {
    const prefix = `O aluno é menor de idade (${calculateAge(form.birthDate)} anos), por isso `
    if (!form.guardianName.trim()) problems.push(`${prefix}o nome do responsável é obrigatório. Preencha "Nome do responsável" na seção "Responsável".`)
    if (!form.guardianPhone.trim()) problems.push(`${prefix}o telefone do responsável é obrigatório. Preencha o "Telefone" na seção "Responsável".`)
  }
  return problems
}

const errorMessage = (err: unknown, fallback: string) => (err instanceof ApiError ? err.message : fallback)

function toForm(student: StudentDetail): FormState {
  const form: FormState = {
    ...emptyForm,
    fullName: student.fullName,
    birthDate: student.birthDate,
    startDate: student.startDate ?? '',
    status: student.status,
  }
  for (const field of TEXT_FIELDS) form[field] = student[field] ?? ''
  return form
}

function toCreatePayload(form: FormState): StudentInput {
  const payload: StudentInput = { fullName: form.fullName.trim(), birthDate: form.birthDate, status: form.status }
  if (form.startDate) payload.startDate = form.startDate
  for (const field of TEXT_FIELDS) {
    const value = form[field].trim()
    if (value) payload[field] = value
  }
  return payload
}

// No PATCH, texto vazio limpa o campo; datas precisam de clearFields.
function toUpdatePayload(form: FormState, original: StudentDetail): StudentUpdateInput {
  const payload: StudentUpdateInput = { fullName: form.fullName.trim(), birthDate: form.birthDate, status: form.status }
  for (const field of TEXT_FIELDS) payload[field] = form[field].trim()
  if (form.startDate) payload.startDate = form.startDate
  else if (original.startDate) payload.clearFields = ['startDate']
  return payload
}

function ErrorText({ children }: { children: ReactNode }) {
  return <p role="alert" style={{ color: '#c0392b', margin: '0 0 1rem', whiteSpace: 'pre-line', fontWeight: 600, border: '1px solid #c0392b', borderRadius: 8, padding: '0.75rem 1rem', background: '#fdecea' }}>{children}</p>
}

function DeleteCard({ student, deleting, onCancel, onConfirm }: { student: Pick<Student, 'fullName' | 'code'>; deleting: boolean; onCancel: () => void; onConfirm: () => void }) {
  return (
    <section className="card detail-card" style={{ marginBottom: '1rem', minHeight: 0 }}>
      <h2>Excluir aluno</h2>
      <p>Tem certeza que deseja excluir o aluno <strong>{student.fullName}</strong>?</p>
      <div className="form-actions">
        <Button variant="secondary" onClick={onCancel} disabled={deleting}><X size={18} />Cancelar</Button>
        <Button variant="ghost" onClick={onConfirm} disabled={deleting}><Trash2 size={18} />{deleting ? 'Excluindo...' : 'Confirmar exclusão'}</Button>
      </div>
    </section>
  )
}

export function StudentsList() {
  // Esconde acoes de escrita para perfis somente leitura (o backend tambem bloqueia).
  const canEdit = useAuth().can('alunos:editar')
  const [students, setStudents] = useState<Student[]>([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState<string | null>(null)
  const [actionError, setActionError] = useState<string | null>(null)
  const flashMessage = useFlashMessage()
  const [deleteSuccess, setDeleteSuccess] = useState<string | null>(null)
  const successMessage = deleteSuccess ?? flashMessage

  const [searchInput, setSearchInput] = useState('')
  const [search, setSearch] = useState('')
  const [statusFilter, setStatusFilter] = useState<'' | StudentStatus>('')
  const [modalityFilter, setModalityFilter] = useState('')
  const [sexFilter, setSexFilter] = useState('')
  const [page, setPage] = useState(0)
  const [totalPages, setTotalPages] = useState(0)
  const [totalElements, setTotalElements] = useState(0)

  const [toDelete, setToDelete] = useState<Student | null>(null)
  const [deleting, setDeleting] = useState(false)

  const fetchStudents = useCallback(async () => {
    setLoading(true)
    setError(null)
    try {
      const result = await studentService.list({
        search: search || undefined,
        status: statusFilter || undefined,
        modality: modalityFilter || undefined,
        sex: sexFilter || undefined,
        page,
        size: PAGE_SIZE,
      })
      setStudents(result.content)
      setTotalPages(result.totalPages)
      setTotalElements(result.totalElements)
    } catch (err) {
      setError(errorMessage(err, 'Não foi possível carregar os alunos.'))
      setStudents([])
    } finally {
      setLoading(false)
    }
  }, [search, statusFilter, modalityFilter, sexFilter, page])

  useEffect(() => {
    fetchStudents()
  }, [fetchStudents])

  function handleSearchSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    setPage(0)
    setSearch(searchInput.trim())
  }

  async function handleDelete() {
    if (!toDelete) return
    setDeleting(true)
    setActionError(null)
    setDeleteSuccess(null)
    try {
      await studentService.delete(toDelete.id)
      setDeleteSuccess(`Aluno ${toDelete.fullName} excluído com sucesso!`)
      setToDelete(null)
      // Se era o ultimo item da pagina, volta uma pagina; senao recarrega a atual.
      if (students.length === 1 && page > 0) setPage(page - 1)
      else await fetchStudents()
    } catch (err) {
      setActionError(errorMessage(err, 'Não foi possível excluir o aluno.'))
      setToDelete(null)
    } finally {
      setDeleting(false)
    }
  }

  const newStudentLink = (label: string) => canEdit ? <Link className="button button-primary" to="/alunos/novo"><Plus size={17} />{label}</Link> : undefined
  const hasFilters = Boolean(search || statusFilter || modalityFilter || sexFilter)

  return (
    <>
      <PageHeader title="Alunos" description="Gerencie os alunos cadastrados na AERA." action={newStudentLink('Novo aluno')} />

      {successMessage && <SuccessText>{successMessage}</SuccessText>}
      {actionError && <ErrorText>{actionError}</ErrorText>}
      {toDelete && <DeleteCard student={toDelete} deleting={deleting} onCancel={() => setToDelete(null)} onConfirm={handleDelete} />}

      <section className="card list-card">
        <div className="toolbar">
          <form className="search-input" onSubmit={handleSearchSubmit} style={{ display: 'flex', alignItems: 'center' }}>
            <Search size={18} />
            <input
              aria-label="Buscar por nome, código ou responsável"
              placeholder="Buscar por nome, código ou responsável"
              value={searchInput}
              onChange={(e) => setSearchInput(e.target.value)}
            />
          </form>
          <div className="toolbar-filters">
            <label className="compact-select">
              <select aria-label="Situação" value={statusFilter} onChange={(e) => { setStatusFilter(e.target.value as '' | StudentStatus); setPage(0) }}>
                <option value="">Situação (todas)</option>
                {(Object.keys(STATUS_LABELS) as StudentStatus[]).map((value) => <option key={value} value={value}>{STATUS_LABELS[value]}</option>)}
              </select>
              <ChevronDown size={15} />
            </label>
            <label className="compact-select">
              <select aria-label="Modalidade" value={modalityFilter} onChange={(e) => { setModalityFilter(e.target.value); setPage(0) }}>
                <option value="">Modalidade (todas)</option>
                {MODALITY_OPTIONS.map((option) => <option key={option} value={option}>{option}</option>)}
              </select>
              <ChevronDown size={15} />
            </label>
            <label className="compact-select">
              <select aria-label="Sexo" value={sexFilter} onChange={(e) => { setSexFilter(e.target.value); setPage(0) }}>
                <option value="">Sexo (todos)</option>
                {SEX_FILTER_OPTIONS.map((option) => <option key={option} value={option}>{option}</option>)}
              </select>
              <ChevronDown size={15} />
            </label>
          </div>
        </div>

        <DataTable
          columns={['Código', 'Nome', 'Idade', 'Responsável', 'Telefone', 'Modalidade', 'Situação', 'Cadastro', 'Ações']}
          empty={
            loading ? (
              <EmptyState icon={<GraduationCap size={25} />} title="Carregando alunos..." />
            ) : error ? (
              <EmptyState icon={<GraduationCap size={25} />} title="Erro ao carregar." description={error} action={<Button variant="secondary" onClick={() => fetchStudents()}>Tentar novamente</Button>} />
            ) : hasFilters ? (
              <EmptyState icon={<GraduationCap size={25} />} title="Nenhum aluno encontrado." description="Ajuste a busca ou os filtros." />
            ) : (
              <EmptyState icon={<GraduationCap size={25} />} title="Nenhum aluno cadastrado." description="Cadastre o primeiro aluno para começar a organizar as informações." action={newStudentLink('Cadastrar primeiro aluno')} />
            )
          }
        >
          {!loading && !error && students.length > 0
            ? students.map((student) => (
                <tr key={student.id}>
                  <td>{student.code}</td>
                  <td>{student.fullName}</td>
                  <td>{calculateAge(student.birthDate)}</td>
                  <td>{student.guardianName || '—'}</td>
                  <td>{student.phone || '—'}</td>
                  <td>{student.modality || '—'}</td>
                  <td><StatusBadge tone={student.status === 'ATIVO' ? 'success' : 'neutral'}>{STATUS_LABELS[student.status]}</StatusBadge></td>
                  <td>{formatDate(student.createdAt)}</td>
                  <td>
                    <Link className="icon-button" to={`/alunos/${student.id}`} aria-label={`Ver detalhes de ${student.fullName}`}><Eye size={18} /></Link>
                    {canEdit && <>
                      <Link className="icon-button" to={`/alunos/${student.id}/editar`} aria-label={`Editar ${student.fullName}`}><Pencil size={18} /></Link>
                      <button className="icon-button" type="button" aria-label={`Excluir ${student.fullName}`} onClick={() => setToDelete(student)}><Trash2 size={18} /></button>
                    </>}
                  </td>
                </tr>
              ))
            : null}
        </DataTable>

        <div className="pagination">
          <span>{totalElements === 0 ? 'Mostrando 0 registros' : `Página ${page + 1} de ${Math.max(totalPages, 1)} — ${totalElements} registro(s)`}</span>
          <div>
            <button disabled={page <= 0 || loading} onClick={() => setPage((p) => Math.max(0, p - 1))}>Anterior</button>
            <button disabled={page >= totalPages - 1 || loading} onClick={() => setPage((p) => p + 1)}>Próximo</button>
          </div>
        </div>
      </section>
    </>
  )
}

// Select controlado que preserva valores legados fora da lista de opcoes.
function Choice({ label, options, value, onChange, required }: { label: string; options: string[]; value: string; onChange: (value: string) => void; required?: boolean }) {
  const all = value && !options.includes(value) ? [...options, value] : options
  return (
    <Field label={label} required={required}>
      <select value={value} onChange={(e) => onChange(e.target.value)}>
        <option value="">Selecionar</option>
        {all.map((option) => <option key={option} value={option}>{option}</option>)}
      </select>
    </Field>
  )
}

// Cadastro (/alunos/novo) e edicao (/alunos/:id/editar) compartilham o mesmo formulario.
export function StudentForm() {
  const { id } = useParams<{ id: string }>()
  const isEdit = Boolean(id)
  const navigate = useNavigate()

  const [form, setForm] = useState<FormState>(emptyForm)
  const [original, setOriginal] = useState<StudentDetail | null>(null)
  const [loading, setLoading] = useState(isEdit)
  const [loadError, setLoadError] = useState<string | null>(null)
  const [saving, setSaving] = useState(false)
  const [error, setError] = useState<string | null>(null)

  useEffect(() => {
    if (!id) return
    let active = true
    studentService.getById(id)
      .then((student) => {
        if (!active) return
        setOriginal(student)
        setForm(toForm(student))
      })
      .catch((err) => active && setLoadError(errorMessage(err, 'Não foi possível carregar o aluno.')))
      .finally(() => active && setLoading(false))
    return () => { active = false }
  }, [id])

  const set = <K extends keyof FormState>(key: K, value: FormState[K]) => setForm((prev) => ({ ...prev, [key]: value }))
  const numeric = (key: NumericField) => ({
    value: applyMask(form[key], NUMERIC_FIELDS[key].mask),
    onChange: (e: { target: { value: string } }) => set(key, e.target.value.replace(/\D/g, '').slice(0, NUMERIC_FIELDS[key].digits)),
    inputMode: 'numeric' as const,
    placeholder: NUMERIC_FIELDS[key].mask.replace(/#/g, '0'),
  })
  const rgInput = {
    value: form.rg,
    onChange: (e: { target: { value: string } }) => set('rg', e.target.value.toUpperCase().replace(/[^0-9X]/g, '').slice(0, 11)),
    inputMode: 'numeric' as const,
    placeholder: '000000000',
  }
  const text = (key: TextField) => ({ value: form[key], onChange: (e: { target: { value: string } }) => set(key, e.target.value) })

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    setError(null)

    const problems = validateForm(form)
    if (problems.length > 0) {
      setError(problems.join('\n'))
      window.scrollTo({ top: 0, behavior: 'smooth' })
      return
    }

    setSaving(true)
    try {
      const saved = isEdit && id && original
        ? await studentService.update(id, toUpdatePayload(form, original))
        : await studentService.create(toCreatePayload(form))
      navigate(`/alunos/${saved.id}`, { state: { success: isEdit ? `Alterações do aluno ${saved.fullName} salvas com sucesso!` : `Aluno ${saved.fullName} cadastrado com sucesso!` } })
    } catch (err) {
      setError(errorMessage(err, isEdit ? 'Não foi possível salvar as alterações.' : 'Não foi possível cadastrar o aluno.'))
      window.scrollTo({ top: 0, behavior: 'smooth' })
      setSaving(false)
    }
  }

  const title = isEdit ? 'Editar aluno' : 'Cadastrar aluno'

  if (loading) {
    return <><Breadcrumb items={['Alunos', title]} /><EmptyState icon={<UserRound size={25} />} title="Carregando aluno..." /></>
  }
  if (loadError) {
    return (
      <>
        <Breadcrumb items={['Alunos', title]} />
        <EmptyState icon={<UserRound size={25} />} title="Aluno não encontrado." description={loadError} action={<Link className="button button-primary" to="/alunos">Voltar para a lista</Link>} />
      </>
    )
  }

  return (
    <>
      <Breadcrumb items={['Alunos', title]} />
      <PageHeader title={title} description={isEdit ? 'Altere as informações e salve.' : 'Preencha as informações para criar um novo cadastro.'} />
      {error && <ErrorText>{error}</ErrorText>}
      <form onSubmit={handleSubmit} className="form-card" noValidate>
        <FormSection title="Dados pessoais" description="Informações de identificação do aluno.">
          <Field label="Nome completo" required wide><input maxLength={65} value={form.fullName} onChange={(e) => set('fullName', e.target.value)} /></Field>
          <Field label="Data de nascimento" required><input type="date" max={todayIso()} value={form.birthDate} onChange={(e) => set('birthDate', e.target.value)} /></Field>
          <Choice label="Sexo" required options={SEX_OPTIONS} value={form.sex} onChange={(v) => set('sex', v)} />
          <Field label="CPF"><input {...numeric('cpf')} /></Field>
          <Field label="RG"><input {...rgInput} /></Field>
          <Field label="Endereço" wide><input maxLength={60} {...text('address')} /></Field>
          <Field label="Bairro"><input maxLength={20} {...text('neighborhood')} /></Field>
          <Field label="Cidade"><input maxLength={20} {...text('city')} /></Field>
          <Field label="CEP"><input {...numeric('zipCode')} /></Field>
        </FormSection>

        <FormSection title="Contato" description="Canais de contato do aluno.">
          <Field label="Telefone" required><input {...numeric('phone')} /></Field>
          <Field label="WhatsApp"><input {...numeric('whatsapp')} /></Field>
          <Field label="E-mail" wide><input type="email" maxLength={255} placeholder="nome@email.com" {...text('email')} /></Field>
        </FormSection>

        <FormSection title="Responsável" description="Obrigatório (nome e telefone) quando o aluno for menor de 18 anos.">
          <Field label="Nome do responsável" required={isMinor(form.birthDate)} wide><input maxLength={60} {...text('guardianName')} /></Field>
          <Field label="CPF do responsável"><input {...numeric('guardianCpf')} /></Field>
          <Field label="Telefone" required={isMinor(form.birthDate)}><input {...numeric('guardianPhone')} /></Field>
          <Field label="WhatsApp"><input {...numeric('guardianWhatsapp')} /></Field>
          <Choice label="Parentesco" options={RELATIONSHIP_OPTIONS} value={form.relationship} onChange={(v) => set('relationship', v)} />
        </FormSection>

        <FormSection title="Informações esportivas" description="Vínculo do aluno com as atividades da AERA.">
          <Choice label="Modalidade" options={MODALITY_OPTIONS} value={form.modality} onChange={(v) => set('modality', v)} />
          <Choice label="Nível" options={LEVEL_OPTIONS} value={form.level} onChange={(v) => set('level', v)} />
          <Field label="Turma"><input maxLength={25} {...text('classGroup')} /></Field>
          <Field label="Data de entrada"><input type="date" value={form.startDate} onChange={(e) => set('startDate', e.target.value)} /></Field>
          <Field label="Situação" required>
            <select value={form.status} onChange={(e) => set('status', e.target.value as StudentStatus)}>
              {(Object.keys(STATUS_LABELS) as StudentStatus[]).map((value) => <option key={value} value={value}>{STATUS_LABELS[value]}</option>)}
            </select>
          </Field>
        </FormSection>

        <FormSection title="Saúde e alimentação" description="Informações importantes para a segurança do aluno durante as atividades.">
          <Field label="Alergias" wide><textarea rows={3} maxLength={255} placeholder="Ex.: medicamentos, picada de insetos, protetor solar. Deixe em branco se não houver." {...text('allergies')} /></Field>
          <Field label="Limitações físicas" wide><textarea rows={3} maxLength={255} placeholder="Ex.: problema cardíaco, asma, restrição de movimento. Deixe em branco se não houver." {...text('physicalLimitations')} /></Field>
          <Field label="Intolerâncias e restrições alimentares" wide><textarea rows={3} maxLength={255} placeholder="Ex.: lactose, glúten, amendoim. Deixe em branco se não houver." {...text('foodRestrictions')} /></Field>
          <Field label="Deficiência" wide><textarea rows={3} maxLength={255} placeholder="Informe a deficiência e os cuidados relevantes para as atividades, se houver." {...text('disability')} /></Field>
        </FormSection>

        <FormSection title="Informações adicionais">
          <Field label="Observações" wide><textarea rows={4} maxLength={255} placeholder="Informações relevantes para a equipe." {...text('notes')} /></Field>
          <Field label="Informações importantes" wide><textarea rows={4} maxLength={255} placeholder="Cuidados, restrições ou informações adicionais." {...text('importantInformation')} /></Field>
        </FormSection>

        <div className="form-actions">
          <Link className="button button-secondary" to={isEdit && id ? `/alunos/${id}` : '/alunos'}>Cancelar</Link>
          <Button type="submit" disabled={saving}>
            {isEdit ? <Save size={18} /> : <UserRoundPlus size={18} />}
            {saving ? 'Salvando...' : isEdit ? 'Salvar alterações' : 'Salvar aluno'}
          </Button>
        </div>
      </form>
    </>
  )
}

function DetailList({ items }: { items: [string, ReactNode, boolean?][] }) {
  return (
    <dl className="detail-list">
      {items.map(([label, value, wide]) => (
        <div key={label} className={wide ? 'detail-list-wide' : undefined}>
          <dt>{label}</dt>
          <dd>{value || '—'}</dd>
        </div>
      ))}
    </dl>
  )
}

export function StudentDetails() {
  const { id } = useParams<{ id: string }>()
  const canEdit = useAuth().can('alunos:editar')
  const navigate = useNavigate()

  const [student, setStudent] = useState<StudentDetail | null>(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState<string | null>(null)
  const [actionError, setActionError] = useState<string | null>(null)
  const [changingStatus, setChangingStatus] = useState(false)
  const [confirmingDelete, setConfirmingDelete] = useState(false)
  const [deleting, setDeleting] = useState(false)

  const successMessage = useFlashMessage()

  useEffect(() => {
    if (!id) return
    let active = true
    studentService.getById(id)
      .then((data) => active && setStudent(data))
      .catch((err) => active && setError(errorMessage(err, 'Não foi possível carregar o aluno.')))
      .finally(() => active && setLoading(false))
    return () => { active = false }
  }, [id])

  async function handleToggleStatus() {
    if (!id || !student) return
    setActionError(null)
    setChangingStatus(true)
    try {
      setStudent(await studentService.updateStatus(id, student.status === 'ATIVO' ? 'INATIVO' : 'ATIVO'))
    } catch (err) {
      setActionError(errorMessage(err, 'Não foi possível alterar a situação.'))
    } finally {
      setChangingStatus(false)
    }
  }

  async function handleDelete() {
    if (!id) return
    setActionError(null)
    setDeleting(true)
    try {
      await studentService.delete(id)
      navigate('/alunos', { state: { success: `Aluno ${student?.fullName ?? ''} excluído com sucesso!`.replace('  ', ' ') } })
    } catch (err) {
      setActionError(errorMessage(err, 'Não foi possível excluir o aluno.'))
      setDeleting(false)
      setConfirmingDelete(false)
    }
  }

  if (loading) {
    return <><Breadcrumb items={['Alunos', 'Detalhes do aluno']} /><EmptyState icon={<UserRound size={25} />} title="Carregando aluno..." /></>
  }
  if (error || !student) {
    return (
      <>
        <Breadcrumb items={['Alunos', 'Detalhes do aluno']} />
        <EmptyState icon={<UserRound size={25} />} title="Aluno não encontrado." description={error ?? 'O aluno solicitado não existe ou foi removido.'} action={<Link className="button button-primary" to="/alunos">Voltar para a lista</Link>} />
      </>
    )
  }

  return (
    <>
      <Breadcrumb items={['Alunos', student.fullName]} />

      <section className="detail-head">
        <div className="student-avatar-large"><UserRound size={27} /></div>
        <div>
          <span className="eyebrow">Aluno · {student.code}</span>
          <h1>{student.fullName}</h1>
          <p><StatusBadge tone={student.status === 'ATIVO' ? 'success' : 'neutral'}>{STATUS_LABELS[student.status]}</StatusBadge></p>
        </div>
        {canEdit && <div className="detail-actions">
          <Button variant="secondary" onClick={handleToggleStatus} disabled={changingStatus}>
            <Power size={18} />{changingStatus ? 'Salvando...' : student.status === 'ATIVO' ? 'Inativar' : 'Reativar'}
          </Button>
          <Link className="button button-secondary" to={`/alunos/${student.id}/editar`}><Pencil size={18} />Editar</Link>
          <Button variant="ghost" onClick={() => setConfirmingDelete(true)}><Trash2 size={18} />Excluir</Button>
        </div>}
      </section>

      {successMessage && <SuccessText>{successMessage}</SuccessText>}
      {actionError && <ErrorText>{actionError}</ErrorText>}
      {confirmingDelete && <DeleteCard student={student} deleting={deleting} onCancel={() => setConfirmingDelete(false)} onConfirm={handleDelete} />}

      <section className="detail-grid">
        <section className="card detail-card">
          <h2>Dados gerais</h2>
          <DetailList items={[
            ['Data de nascimento', `${formatDate(student.birthDate)} (${calculateAge(student.birthDate)} anos)`],
            ['Sexo', student.sex],
            ['CPF', student.cpf],
            ['RG', student.rg],
            ['Endereço', student.address, true],
            ['Bairro', student.neighborhood],
            ['Cidade', student.city],
            ['CEP', student.zipCode],
            ['Telefone', student.phone],
            ['WhatsApp', student.whatsapp],
            ['E-mail', student.email, true],
          ]} />
        </section>

        <section className="card detail-card">
          <h2>Responsável</h2>
          <DetailList items={[
            ['Nome', student.guardianName, true],
            ['CPF', student.guardianCpf],
            ['Parentesco', student.relationship],
            ['Telefone', student.guardianPhone],
            ['WhatsApp', student.guardianWhatsapp],
          ]} />
        </section>

        <section className="card detail-card">
          <h2>Informações esportivas</h2>
          <DetailList items={[
            ['Modalidade', student.modality],
            ['Nível', student.level],
            ['Turma', student.classGroup],
            ['Data de entrada', formatDate(student.startDate)],
            ['Cadastrado em', formatDate(student.createdAt)],
          ]} />
        </section>

        <section className="card detail-card">
          <h2>Saúde e alimentação</h2>
          <DetailList items={[
            ['Alergias', student.allergies, true],
            ['Limitações físicas', student.physicalLimitations, true],
            ['Intolerâncias e restrições alimentares', student.foodRestrictions, true],
            ['Deficiência', student.disability, true],
          ]} />
        </section>

        <section className="card detail-card">
          <h2>Observações</h2>
          <DetailList items={[
            ['Observações', student.notes, true],
            ['Informações importantes', student.importantInformation, true],
          ]} />
        </section>
      </section>
    </>
  )
}
