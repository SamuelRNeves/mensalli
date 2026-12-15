import { useEffect, type ReactNode } from 'react'
import type { StatusCobranca } from '../types'

export function Logo({ claro = false }: { claro?: boolean }) {
  return (
    <span className={claro ? 'logo logo-claro' : 'logo'}>
      <svg viewBox="0 0 32 32" width="26" height="26" aria-hidden="true">
        <rect width="32" height="32" rx="6" className="logo-fundo" />
        <path d="M8 23V10.5l8 7 8-7V23" fill="none" className="logo-traco" strokeWidth="2.6" strokeLinejoin="round" />
        <rect x="8" y="25.5" width="16" height="1.8" rx=".9" fill="#3FA36B" />
      </svg>
      <span className="logo-nome">mensalli</span>
    </span>
  )
}

export function Modal({ titulo, aberto, onFechar, children }: {
  titulo: string
  aberto: boolean
  onFechar: () => void
  children: ReactNode
}) {
  useEffect(() => {
    if (!aberto) return
    const esc = (e: KeyboardEvent) => e.key === 'Escape' && onFechar()
    window.addEventListener('keydown', esc)
    return () => window.removeEventListener('keydown', esc)
  }, [aberto, onFechar])

  if (!aberto) return null
  return (
    <div className="modal-fundo" onMouseDown={onFechar}>
      <div className="modal" role="dialog" aria-modal="true" aria-label={titulo} onMouseDown={(e) => e.stopPropagation()}>
        <header className="modal-topo">
          <h2>{titulo}</h2>
          <button className="fechar" onClick={onFechar} aria-label="Fechar">
            <svg viewBox="0 0 16 16" width="16" height="16" aria-hidden="true">
              <path d="M3 3l10 10M13 3L3 13" stroke="currentColor" strokeWidth="1.6" strokeLinecap="round" />
            </svg>
          </button>
        </header>
        {children}
      </div>
    </div>
  )
}

const ROTULO: Record<StatusCobranca, string> = {
  PENDENTE: 'A vencer',
  PAGA: 'Paga',
  VENCIDA: 'Em atraso',
  CANCELADA: 'Cancelada',
  ESTORNADA: 'Estornada',
}

export function Status({ status }: { status: StatusCobranca }) {
  return <span className={`status status-${status.toLowerCase()}`}>{ROTULO[status]}</span>
}

export function Cabecalho({ titulo, descricao, acoes }: { titulo: string; descricao?: ReactNode; acoes?: ReactNode }) {
  return (
    <header className="cabecalho">
      <div>
        <h1>{titulo}</h1>
        {descricao && <p className="cabecalho-desc">{descricao}</p>}
      </div>
      {acoes && <div className="cabecalho-acoes">{acoes}</div>}
    </header>
  )
}

export function Erro({ erro }: { erro: unknown }) {
  if (!erro) return null
  const msg = erro instanceof Error ? erro.message : 'Erro inesperado'
  return (
    <p className="aviso aviso-erro" role="alert">
      {msg}
    </p>
  )
}

export function Vazio({ titulo, children }: { titulo: string; children?: ReactNode }) {
  return (
    <div className="vazio">
      <strong>{titulo}</strong>
      {children && <p>{children}</p>}
    </div>
  )
}
