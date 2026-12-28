export type NavigationItem = { label: string; href: string; icon: React.ComponentType<{ size?: number; strokeWidth?: number }> }
export type StatusTone = 'success' | 'warning' | 'danger' | 'neutral' | 'info'

export type PageResult<T> = {
  content: T[]
  page: number
  size: number
  totalElements: number
  totalPages: number
}

export type StudentStatus = 'ATIVO' | 'INATIVO'
export type AssetCondition = 'NOVO' | 'BOM' | 'REGULAR' | 'NECESSITA_MANUTENCAO' | 'DANIFICADO' | 'INUTILIZADO'
export type AssetStatus = 'DISPONIVEL' | 'EM_USO' | 'EMPRESTADO' | 'EM_MANUTENCAO' | 'BAIXADO'

export type Student = {
  id: string
  code: string
  fullName: string
  birthDate: string
  phone?: string
  whatsapp?: string
  email?: string
  guardianName?: string
  modality?: string
  status: StudentStatus
  createdAt: string
}

export type StudentInput = Omit<Student, 'id' | 'code' | 'createdAt'> & {
  sex?: string
  cpf?: string
  rg?: string
  address?: string
  neighborhood?: string
  city?: string
  zipCode?: string
  guardianCpf?: string
  guardianPhone?: string
  guardianWhatsapp?: string
  relationship?: string
  level?: string
  classGroup?: string
  startDate?: string
  notes?: string
  importantInformation?: string
  allergies?: string
  physicalLimitations?: string
  foodRestrictions?: string
  disability?: string
}

/** Ficha completa devolvida por GET /alunos/{id}. Campos opcionais vazios chegam como null. */
export type StudentDetail = Student & Omit<StudentInput, keyof Student>

/** Campos que o PATCH aceita limpar explicitamente (necessario para datas). */
export type StudentUpdateInput = Partial<StudentInput> & { clearFields?: string[] }

export type Asset = {
  id: string
  code: string
  name: string
  category: string
  description?: string
  quantity: number
  unit: string
  location?: string
  condition: AssetCondition
  status: AssetStatus
  acquisitionDate?: string
  acquisitionValue?: number
  supplier?: string
  notes?: string
  archived: boolean
  sponsorId?: string | null
  sponsorName?: string | null
}

export type AssetInput = Omit<Asset, 'id' | 'description' | 'archived' | 'sponsorName'> & { description: string }

/** Patrocinador (empresa que doa para a instituicao). Campos vazios chegam como null. */
export type Sponsor = {
  id: string
  name: string
  cnpj?: string | null
  contactName?: string | null
  phone?: string | null
  email?: string | null
  address?: string | null
  notes?: string | null
}

/** Resumo de empresas colaboradoras (GET /patrocinadores/resumo). */
export type SponsorSummary = { total: number }

/** Formulario de patrocinador: texto; o backend trata vazio como nulo. */
export type SponsorInput = { name: string; cnpj: string; contactName: string; phone: string; email: string; address: string; notes: string }

export type AssetSummary = {
  total: number
  available: number
  inUse: number
  maintenance: number
  damaged: number
}

export type StudentSummary = DashboardSummary['students']

export type DashboardSummary = {
  students: { total: number; active: number; inactive: number; new: number }
  assets: { total: number; available: number; inUse: number; maintenance: number; damaged: number }
}

export type UserRole = 'ADMIN' | 'SECRETARIA'

export type CurrentUser = {
  id: string
  name: string
  email: string
  role: UserRole
  mustChangePassword: boolean
}

export type AppUser = CurrentUser & {
  active: boolean
  createdAt: string
  lastLoginAt?: string | null
}

export type AppUserInput = { name: string; email: string; role: UserRole; temporaryPassword: string }
export type AppUserUpdateInput = { name?: string; email?: string; role?: UserRole; active?: boolean }

/** Dados da instituicao devolvidos por GET /instituicao. Campos vazios chegam como null. */
export type Institution = { name: string | null; cnpj: string | null; phone: string | null; email: string | null; address: string | null }

/** Formulario da tela: todos os campos como texto; o backend trata vazio como nulo. */
export type InstitutionInput = { name: string; cnpj: string; phone: string; email: string; address: string }
