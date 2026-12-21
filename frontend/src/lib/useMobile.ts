import { useSyncExternalStore } from 'react'

/** Largura abaixo da qual o Mensalli usa o layout de celular (cartões, barra inferior). */
const CONSULTA = '(max-width: 760px)'

function assinar(callback: () => void) {
  const mq = window.matchMedia(CONSULTA)
  mq.addEventListener('change', callback)
  return () => mq.removeEventListener('change', callback)
}

export function useMobile() {
  return useSyncExternalStore(
    assinar,
    () => window.matchMedia(CONSULTA).matches,
    () => false,
  )
}
