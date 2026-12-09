import { createContext, useCallback, useContext, useEffect, useState, type ReactNode } from 'react'
import { useQueryClient } from '@tanstack/react-query'
import { api, setUnauthorizedHandler, tokenStore } from '../lib/api'
import type { TokenResponse, Usuario } from '../types'

interface AuthState {
  usuario: Usuario | null
  carregando: boolean
  entrar: (email: string, senha: string) => Promise<void>
  registrar: (dados: { nomeNegocio: string; nome: string; email: string; senha: string }) => Promise<void>
  sair: () => void
}

const AuthContext = createContext<AuthState | null>(null)

export function AuthProvider({ children }: { children: ReactNode }) {
  const [usuario, setUsuario] = useState<Usuario | null>(null)
  const [carregando, setCarregando] = useState(() => tokenStore.get() !== null)
  const queryClient = useQueryClient()

  const sair = useCallback(() => {
    tokenStore.set(null)
    setUsuario(null)
    queryClient.clear()
  }, [queryClient])

  useEffect(() => {
    setUnauthorizedHandler(sair)
    if (!tokenStore.get()) return
    api<Usuario>('/auth/me')
      .then(setUsuario)
      .catch(() => sair())
      .finally(() => setCarregando(false))
  }, [sair])

  const aplicar = (r: TokenResponse) => {
    tokenStore.set(r.token)
    setUsuario(r.usuario)
  }

  const entrar = async (email: string, senha: string) => {
    aplicar(await api<TokenResponse>('/auth/login', { method: 'POST', body: { email, senha } }))
  }

  const registrar = async (dados: { nomeNegocio: string; nome: string; email: string; senha: string }) => {
    aplicar(await api<TokenResponse>('/auth/registrar', { method: 'POST', body: dados }))
  }

  return (
    <AuthContext.Provider value={{ usuario, carregando, entrar, registrar, sair }}>{children}</AuthContext.Provider>
  )
}

export function useAuth() {
  const ctx = useContext(AuthContext)
  if (!ctx) throw new Error('useAuth precisa estar dentro de <AuthProvider>')
  return ctx
}
