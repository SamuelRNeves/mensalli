/* Ícones de traço simples, desenhados para 24px. Herdam a cor do texto. */
import type { ReactNode } from 'react'

function Icone({ children }: { children: ReactNode }) {
  return (
    <svg viewBox="0 0 24 24" width="24" height="24" fill="none" stroke="currentColor" strokeWidth="1.8"
      strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
      {children}
    </svg>
  )
}

export const IconeResumo = () => (
  <Icone>
    <path d="M4 20V10M10 20V4M16 20v-7M22 20H2" />
  </Icone>
)

export const IconeCobrancas = () => (
  <Icone>
    <rect x="3" y="5" width="18" height="14" rx="2" />
    <path d="M3 10h18M7 15h4" />
  </Icone>
)

export const IconeAlunos = () => (
  <Icone>
    <circle cx="9" cy="8" r="3.5" />
    <path d="M2.5 20c.6-3.5 3.3-5.5 6.5-5.5s5.9 2 6.5 5.5M16 4.8a3.5 3.5 0 0 1 0 6.4M18.5 14.8c1.7.8 2.8 2.6 3 5.2" />
  </Icone>
)

export const IconeMais = () => (
  <Icone>
    <path d="M4 7h16M4 12h16M4 17h16" />
  </Icone>
)

export const IconeSeta = () => (
  <svg viewBox="0 0 16 16" width="16" height="16" fill="none" stroke="currentColor" strokeWidth="1.8"
    strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
    <path d="M6 3l5 5-5 5" />
  </svg>
)
