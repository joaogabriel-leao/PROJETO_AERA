export class ApiError extends Error {
  constructor(public status: number, message: string, public details?: unknown, public code?: string) {
    super(message)
    this.name = 'ApiError'
  }
}

const apiBaseUrl = (import.meta.env.VITE_API_BASE_URL || '/api').replace(/\/$/, '')

// Tempo maximo de espera por uma resposta (inclui a leitura do corpo).
// Sem isso, uma conexao ruim deixaria "Salvando..." girando indefinidamente.
const REQUEST_TIMEOUT_MS = 15000
const TIMEOUT_MESSAGE = 'A conexão está lenta ou o servidor não respondeu. Tente novamente.'
const CONNECTION_MESSAGE = 'Não foi possível conectar ao servidor. Verifique a conexão e tente novamente.'

/*
 * Executa uma chamada de rede com limite de tempo. Erros de rede e timeouts
 * viram ApiError com status 0, para as telas mostrarem a mensagem certa.
 */
async function withTimeout<T>(run: (signal: AbortSignal) => Promise<T>): Promise<T> {
  const controller = new AbortController()
  const timer = setTimeout(() => controller.abort(), REQUEST_TIMEOUT_MS)
  try {
    return await run(controller.signal)
  } catch (err) {
    if (err instanceof ApiError) throw err
    if (controller.signal.aborted) throw new ApiError(0, TIMEOUT_MESSAGE, undefined, 'TIMEOUT')
    throw new ApiError(0, CONNECTION_MESSAGE, undefined, 'NETWORK')
  } finally {
    clearTimeout(timer)
  }
}

type RequestOptions = Omit<RequestInit, 'body'> & { body?: unknown }

const SAFE_METHODS = new Set(['GET', 'HEAD', 'OPTIONS'])

/*
 * Token CSRF (protecao contra requisicoes forjadas por outros sites).
 * Fica so em memoria: nao vai para localStorage nem para cookie legivel por JS.
 * E obtido em GET /auth/csrf e enviado no header indicado em toda escrita.
 * O backend gera um novo token no login e na troca de senha.
 */
let csrf: { headerName: string; token: string } | null = null
let csrfLoading: Promise<void> | null = null

async function loadCsrfToken() {
  csrfLoading ??= withTimeout(async signal => {
    const response = await fetch(`${apiBaseUrl}/auth/csrf`, { credentials: 'include', headers: { Accept: 'application/json' }, signal })
    if (!response.ok) throw new ApiError(response.status, 'Não foi possível conectar ao servidor.')
    csrf = await response.json()
  })
    .finally(() => { csrfLoading = null })
  return csrfLoading
}

/** Descarta o token atual (ex.: apos login/logout, quando o backend gera outro). */
export function resetCsrfToken() {
  csrf = null
}

/*
 * Avisa a aplicacao quando a sessao expira (401), para voltar ao login.
 * O AuthContext se inscreve aqui.
 */
type UnauthorizedListener = () => void
const unauthorizedListeners = new Set<UnauthorizedListener>()
export function onUnauthorized(listener: UnauthorizedListener) {
  unauthorizedListeners.add(listener)
  return () => { unauthorizedListeners.delete(listener) }
}

type Options = RequestOptions & {
  /** Nao dispara o aviso global de sessao expirada (usado pelo proprio login e pelo /auth/me). */
  skipUnauthorizedHandler?: boolean
}

// Baixa um arquivo gerado pelo back (ex.: planilha Excel) e dispara o download no navegador.
export async function download(path: string, filename: string): Promise<void> {
  const blob = await withTimeout(async signal => {
    const response = await fetch(`${apiBaseUrl}${path}`, { credentials: 'include', signal })
    if (!response.ok) {
      const payload = await response.json().catch(() => null)
      const message = payload && typeof payload === 'object' && 'message' in payload ? String(payload.message) : 'Não foi possível gerar o relatório.'
      throw new ApiError(response.status, message, payload)
    }
    return response.blob()
  })
  const url = URL.createObjectURL(blob)
  const link = document.createElement('a')
  link.href = url
  link.download = filename
  document.body.appendChild(link)
  link.click()
  link.remove()
  URL.revokeObjectURL(url)
}

export async function request<T>(path: string, options: Options = {}, retried = false): Promise<T> {
  const { body, headers, skipUnauthorizedHandler, ...init } = options
  const method = (init.method || 'GET').toUpperCase()
  const isFormData = body instanceof FormData

  if (!SAFE_METHODS.has(method) && !csrf) await loadCsrfToken()

  return withTimeout(async signal => {
    const response = await fetch(`${apiBaseUrl}${path}`, {
      ...init,
      method,
      signal,
      // Envia o cookie de sessao (HttpOnly) junto com a requisicao.
      credentials: 'include',
      headers: {
        Accept: 'application/json',
        ...(isFormData ? {} : { 'Content-Type': 'application/json' }),
        ...(!SAFE_METHODS.has(method) && csrf ? { [csrf.headerName]: csrf.token } : {}),
        ...headers,
      },
      body: body === undefined ? undefined : isFormData ? body : JSON.stringify(body),
    })

    if (response.status === 204) return undefined as T

    const contentType = response.headers.get('content-type') || ''
    const payload = contentType.includes('application/json') ? await response.json() : await response.text()

    if (!response.ok) {
      const code = typeof payload === 'object' && payload && 'error' in payload ? String(payload.error) : undefined

      // Token CSRF expirado (ex.: a sessao foi renovada): busca outro e tenta UMA vez.
      if (response.status === 403 && code === 'CSRF_TOKEN_INVALID' && !retried) {
        resetCsrfToken()
        return request<T>(path, options, true)
      }
      if (response.status === 401 && !skipUnauthorizedHandler) {
        resetCsrfToken()
        unauthorizedListeners.forEach(listener => listener())
      }

      const message = typeof payload === 'object' && payload && 'message' in payload ? String(payload.message) : 'Não foi possível concluir a solicitação.'
      throw new ApiError(response.status, message, payload, code)
    }

    return payload as T
  })
}
