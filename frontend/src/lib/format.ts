const brlFmt = new Intl.NumberFormat('pt-BR', { style: 'currency', currency: 'BRL' })

export const brl = (v: number | null | undefined) => brlFmt.format(Number(v ?? 0))

/** "2026-12-10" → "10/12/2026" sem passar por Date (evita erro de fuso). */
export function data(iso: string | null | undefined) {
  if (!iso) return '—'
  const [a, m, d] = iso.slice(0, 10).split('-')
  return `${d}/${m}/${a}`
}

const MESES = ['jan', 'fev', 'mar', 'abr', 'mai', 'jun', 'jul', 'ago', 'set', 'out', 'nov', 'dez']

/** "2026-12" → "dez/2026" */
export function competencia(c: string) {
  const [a, m] = c.split('-')
  return `${MESES[Number(m) - 1]}/${a}`
}

export function telefone(t: string | null | undefined) {
  if (!t) return '—'
  if (t.length === 11) return `(${t.slice(0, 2)}) ${t.slice(2, 7)}-${t.slice(7)}`
  if (t.length === 10) return `(${t.slice(0, 2)}) ${t.slice(2, 6)}-${t.slice(6)}`
  return t
}

export function periodicidade(meses: number) {
  return { 1: 'Mensal', 3: 'Trimestral', 6: 'Semestral', 12: 'Anual' }[meses] ?? `${meses} meses`
}

/** Link wa.me com a mensagem de cobrança já escrita. */
export function linkWhatsApp(opts: {
  telefone: string | null
  aluno: string
  valor: number
  vencimento: string
  link: string | null
  negocio: string
}) {
  if (!opts.telefone) return null
  const primeiroNome = opts.aluno.split(' ')[0]
  const linhas = [
    `Oi, ${primeiroNome}! Tudo bem?`,
    `Passando para lembrar da sua mensalidade (${opts.negocio}): ${brl(opts.valor)}, com vencimento em ${data(opts.vencimento)}.`,
  ]
  if (opts.link) linhas.push(`Você pode pagar por Pix ou boleto aqui: ${opts.link}`)
  linhas.push('Qualquer dúvida, é só chamar. Obrigado!')
  return `https://wa.me/55${opts.telefone}?text=${encodeURIComponent(linhas.join('\n'))}`
}
