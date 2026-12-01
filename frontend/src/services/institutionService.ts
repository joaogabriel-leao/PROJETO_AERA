import type { Institution, InstitutionInput } from '../types'
import { endpoints } from './endpoints'
import { request } from './http'

export const institutionService = {
  get: () => request<Institution>(endpoints.institution),
  update: (input: InstitutionInput) => request<Institution>(endpoints.institution, { method: 'PUT', body: input }),
}
