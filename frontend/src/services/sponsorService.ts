import type { PageResult, Sponsor, SponsorInput, SponsorSummary } from '../types'
import { endpoints } from './endpoints'
import { download, request } from './http'

const sponsorPath = (id: string) => `${endpoints.sponsors}/${encodeURIComponent(id)}`

export const sponsorService = {
  list: (params: Record<string, string | number | undefined> = {}) => {
    const query = new URLSearchParams(Object.entries(params).filter(([, value]) => value !== undefined).map(([key, value]) => [key, String(value)]))
    return request<PageResult<Sponsor>>(`${endpoints.sponsors}${query.size ? `?${query}` : ''}`)
  },
  summary: () => request<SponsorSummary>(`${endpoints.sponsors}/resumo`),
  getById: (id: string) => request<Sponsor>(sponsorPath(id)),
  create: (input: SponsorInput) => request<Sponsor>(endpoints.sponsors, { method: 'POST', body: input }),
  update: (id: string, input: Partial<SponsorInput>) => request<Sponsor>(sponsorPath(id), { method: 'PATCH', body: input }),
  delete: (id: string) => request<void>(sponsorPath(id), { method: 'DELETE' }),
  exportPlanilha: () => download(`${endpoints.sponsors}/relatorio`, `patrocinadores-${new Date().toISOString().slice(0, 10)}.xlsx`),
}
