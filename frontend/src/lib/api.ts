const BASE = import.meta.env.VITE_API_URL ?? ''
const TOKEN_KEY = 'mensalli.token'

export class ApiError extends Error {
  status: number
  campos?: Record<string, string>

  constructor(status: number, message: string, campos?: Record<string, string>) {
    super(message)
    this.status = status
    this.campos = campos
  }
}

export const tokenStore = {
  get(): string | null {
    try {
      return localStorage.getItem(TOKEN_KEY)
    } catch {
      return null
    }
  },
  set(token: string | null) {
    try {
      if (token) localStorage.setItem(TOKEN_KEY, token)
      else localStorage.removeItem(TOKEN_KEY)
    } catch {
      /* armazenamento indisponível: sessão dura só enquanto a aba estiver aberta */
    }
  },
}

let onUnauthorized: (() => void) | null = null
export function setUnauthorizedHandler(fn: () => void) {
  onUnauthorized = fn
}

export async function api<T>(path: string, init: { method?: string; body?: unknown } = {}): Promise<T> {
  const headers: Record<string, string> = {}
  const token = tokenStore.get()
  if (token) headers.Authorization = `Bearer ${token}`
  if (init.body !== undefined) headers['Content-Type'] = 'application/json'

  const res = await fetch(`${BASE}/api${path}`, {
    method: init.method ?? 'GET',
    headers,
    body: init.body !== undefined ? JSON.stringify(init.body) : undefined,
  })

  if (res.status === 401 && token) {
    onUnauthorized?.()
  }
  if (!res.ok) {
    let message = 'Algo deu errado. Tente novamente.'
    let campos: Record<string, string> | undefined
    try {
      const problem = await res.json()
      if (problem.detail) message = problem.detail
      campos = problem.campos
      if (campos) message = Object.values(campos).join(' · ')
    } catch {
      /* resposta sem corpo */
    }
    if (res.status === 401 && !token) message = 'E-mail ou senha inválidos'
    throw new ApiError(res.status, message, campos)
  }
  if (res.status === 204) return undefined as T
  const text = await res.text()
  return (text ? JSON.parse(text) : undefined) as T
}
