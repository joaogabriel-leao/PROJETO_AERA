import type { Asset, AssetInput, AssetSummary, PageResult } from '../types'
import { endpoints } from './endpoints'
import { download, request } from './http'

export const assetService = {
  summary: () => request<AssetSummary>(`${endpoints.assets}/resumo`),
  list: (params: Record<string, string | number | undefined> = {}) => {
    const query = new URLSearchParams(Object.entries(params).filter(([, value]) => value !== undefined).map(([key, value]) => [key, String(value)]))
    return request<PageResult<Asset>>(`${endpoints.assets}${query.size ? `?${query}` : ''}`)
  },
  getById: (id: string) => request<Asset>(`${endpoints.assets}/${encodeURIComponent(id)}`),
  create: (input: AssetInput) => request<Asset>(endpoints.assets, { method: 'POST', body: input }),
  update: (id: string, input: Partial<AssetInput>) => request<Asset>(`${endpoints.assets}/${encodeURIComponent(id)}`, { method: 'PATCH', body: input }),
  archive: (id: string, archived: boolean) => request<Asset>(`${endpoints.assets}/${encodeURIComponent(id)}`, { method: 'PATCH', body: { archived } }),
  delete: (id: string) => request<void>(`${endpoints.assets}/${encodeURIComponent(id)}`, { method: 'DELETE' }),
  exportPlanilha: () => download(`${endpoints.assets}/relatorio`, `patrimonio-${new Date().toISOString().slice(0, 10)}.xlsx`),
}
