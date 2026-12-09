import { useEffect, type ReactNode } from 'react'
import type { StatusCobranca } from '../types'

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
    <div className="modal-backdrop" onMouseDown={onFechar}>
      <div className="modal" role="dialog" aria-modal="true" aria-label={titulo} onMouseDown={(e) => e.stopPropagation()}>
        <header className="modal-header">
          <h2>{titulo}</h2>
          <button className="icon-btn" onClick={onFechar} aria-label="Fechar">
            ×
          </button>
        </header>
        {children}
      </div>
    </div>
  )
}

const ROTULO: Record<StatusCobranca, string> = {
  PENDENTE: 'Pendente',
  PAGA: 'Paga',
  VENCIDA: 'Vencida',
  CANCELADA: 'Cancelada',
  ESTORNADA: 'Estornada',
}

export function StatusBadge({ status }: { status: StatusCobranca }) {
  return <span className={`badge badge-${status.toLowerCase()}`}>{ROTULO[status]}</span>
}

export function PageHeader({ titulo, subtitulo, acoes }: { titulo: string; subtitulo?: string; acoes?: ReactNode }) {
  return (
    <header className="page-header">
      <div>
        <h1>{titulo}</h1>
        {subtitulo && <p className="muted">{subtitulo}</p>}
      </div>
      {acoes && <div className="page-actions">{acoes}</div>}
    </header>
  )
}

export function Erro({ erro }: { erro: unknown }) {
  if (!erro) return null
  const msg = erro instanceof Error ? erro.message : 'Erro inesperado'
  return <p className="alert alert-erro">{msg}</p>
}

export function Vazio({ children }: { children: ReactNode }) {
  return <div className="vazio">{children}</div>
}
