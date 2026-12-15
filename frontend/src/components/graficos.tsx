import { useState } from 'react'
import { brl, competencia } from '../lib/format'
import type { MesHistorico, ReceitaPlano } from '../types'

/* ------------------------------------------------------------------ */
/* Barras empilhadas: situação das mensalidades de cada mês            */
/* ------------------------------------------------------------------ */

const SERIES = [
  { chave: 'pago', rotulo: 'Pago', cor: 'var(--pago)' },
  { chave: 'aVencer', rotulo: 'A vencer', cor: '#d9a54c' },
  { chave: 'emAtraso', rotulo: 'Em atraso', cor: 'var(--atraso)' },
] as const

/** Escala "redonda" para o eixo: 0, 500, 1000… ou 0, 2 mil, 4 mil… */
function escala(max: number) {
  if (max <= 0) return { topo: 1000, passos: [0, 500, 1000] }
  const bruto = max / 3
  const pot = 10 ** Math.floor(Math.log10(bruto))
  const passo = [1, 2, 2.5, 5, 10].map((m) => m * pot).find((p) => p >= bruto) ?? pot * 10
  const topo = Math.ceil(max / passo) * passo
  const passos: number[] = []
  for (let v = 0; v <= topo + 0.001; v += passo) passos.push(v)
  return { topo, passos }
}

function curto(v: number) {
  if (v >= 1000) return `R$ ${(v / 1000).toLocaleString('pt-BR', { maximumFractionDigits: 1 })} mil`
  return `R$ ${v.toLocaleString('pt-BR')}`
}

export function BarrasMensais({ dados }: { dados: MesHistorico[] }) {
  const [ativo, setAtivo] = useState<number | null>(null)
  const L = 560
  const A = 220
  const m = { topo: 12, dir: 8, base: 28, esq: 64 }
  const larguraUtil = L - m.esq - m.dir
  const alturaUtil = A - m.topo - m.base
  const totais = dados.map((d) => Number(d.pago) + Number(d.aVencer) + Number(d.emAtraso))
  const { topo, passos } = escala(Math.max(...totais, 0))
  const y = (v: number) => m.topo + alturaUtil - (v / topo) * alturaUtil
  const faixa = larguraUtil / dados.length
  const largura = Math.min(44, faixa * 0.55)

  const atual = ativo !== null ? dados[ativo] : null

  return (
    <div className="grafico">
      <ul className="grafico-legenda">
        {SERIES.map((s) => (
          <li key={s.chave}>
            <i style={{ background: s.cor }} /> {s.rotulo}
          </li>
        ))}
      </ul>
      <div className="grafico-area">
        <svg viewBox={`0 0 ${L} ${A}`} role="img" aria-label="Mensalidades por mês de vencimento: pago, a vencer e em atraso">
          {passos.map((p) => (
            <g key={p}>
              <line x1={m.esq} x2={L - m.dir} y1={y(p)} y2={y(p)} className={p === 0 ? 'eixo-base' : 'eixo-grade'} />
              <text x={m.esq - 8} y={y(p)} className="eixo-texto" textAnchor="end" dominantBaseline="middle">
                {curto(p)}
              </text>
            </g>
          ))}
          {dados.map((d, i) => {
            const cx = m.esq + faixa * i + faixa / 2
            let acumulado = 0
            const segmentos = SERIES.map((s) => {
              const v = Number(d[s.chave])
              const seg = { ...s, de: acumulado, ate: acumulado + v }
              acumulado += v
              return seg
            }).filter((s) => s.ate > s.de)
            return (
              <g key={d.competencia} className={ativo !== null && ativo !== i ? 'barra-apagada' : ''}>
                {segmentos.map((s, k) => {
                  const ehTopo = k === segmentos.length - 1
                  const y1 = y(s.ate)
                  // 2px de respiro entre segmentos
                  const h = Math.max(0, y(s.de) - y1 - (k > 0 ? 2 : 0))
                  const r = ehTopo ? Math.min(4, h) : 0
                  const x = cx - largura / 2
                  return (
                    <path
                      key={s.chave}
                      fill={s.cor}
                      d={`M${x},${y1 + h} V${y1 + r} Q${x},${y1} ${x + r},${y1} H${x + largura - r} Q${x + largura},${y1} ${x + largura},${y1 + r} V${y1 + h} Z`}
                    />
                  )
                })}
                <text x={cx} y={A - 8} className="eixo-texto" textAnchor="middle">
                  {competencia(d.competencia).split('/')[0]}
                </text>
                {/* área de toque maior que a barra */}
                <rect
                  x={cx - faixa / 2}
                  y={m.topo}
                  width={faixa}
                  height={alturaUtil}
                  fill="transparent"
                  onMouseEnter={() => setAtivo(i)}
                  onMouseLeave={() => setAtivo(null)}
                  onFocus={() => setAtivo(i)}
                  onBlur={() => setAtivo(null)}
                  tabIndex={0}
                  aria-label={`${competencia(d.competencia)}: pago ${brl(d.pago)}, a vencer ${brl(d.aVencer)}, em atraso ${brl(d.emAtraso)}`}
                />
              </g>
            )
          })}
        </svg>
        {atual && ativo !== null && (
          <div
            className="dica"
            style={{
              left: `${((m.esq + faixa * ativo + faixa / 2) / L) * 100}%`,
              top: `${(y(totais[ativo]) / A) * 100}%`,
            }}
          >
            <strong>Vencimentos de {competencia(atual.competencia)}</strong>
            {SERIES.map((s) => (
              <span key={s.chave}>
                <i style={{ background: s.cor }} />
                {s.rotulo}
                <b>{brl(atual[s.chave])}</b>
              </span>
            ))}
          </div>
        )}
      </div>
      <table className="sr-only">
        <caption>Mensalidades por mês de vencimento</caption>
        <thead>
          <tr>
            <th>Mês</th>
            {SERIES.map((s) => (
              <th key={s.chave}>{s.rotulo}</th>
            ))}
          </tr>
        </thead>
        <tbody>
          {dados.map((d) => (
            <tr key={d.competencia}>
              <td>{competencia(d.competencia)}</td>
              {SERIES.map((s) => (
                <td key={s.chave}>{brl(d[s.chave])}</td>
              ))}
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  )
}

/* ------------------------------------------------------------------ */
/* Rosca: de onde vem a receita mensal (por plano)                     */
/* ------------------------------------------------------------------ */

// Paleta categórica validada (contraste e daltonismo); "Outros" em cinza neutro
const CORES = ['#1f5fae', '#12a39a', '#8a5cc9', '#e07b39']
const COR_OUTROS = '#9aa5b4'
const MAX_FATIAS = 4

export function RoscaPlanos({ dados }: { dados: ReceitaPlano[] }) {
  const [ativo, setAtivo] = useState<number | null>(null)
  const ordenados = [...dados].sort((a, b) => Number(b.receitaMensal) - Number(a.receitaMensal))
  const principais = ordenados.length > MAX_FATIAS ? ordenados.slice(0, MAX_FATIAS - 1) : ordenados
  const resto = ordenados.slice(principais.length)
  const fatias = principais.map((p, i) => ({ nome: p.plano, alunos: p.alunos, valor: Number(p.receitaMensal), cor: CORES[i] }))
  if (resto.length > 0) {
    fatias.push({
      nome: `Outros ${resto.length} planos`,
      alunos: resto.reduce((s, p) => s + p.alunos, 0),
      valor: resto.reduce((s, p) => s + Number(p.receitaMensal), 0),
      cor: COR_OUTROS,
    })
  }
  const total = fatias.reduce((s, f) => s + f.valor, 0)

  const R = 70
  const espessura = 22
  const raio = R - espessura / 2
  const circ = 2 * Math.PI * raio
  const respiro = fatias.length > 1 ? 2 : 0 // 2px de fundo entre fatias
  let deslocamento = 0

  return (
    <div className="rosca">
      <svg viewBox="0 0 160 160" width="160" height="160" role="img" aria-label="Receita mensal por plano">
        <g transform="rotate(-90 80 80)">
          {total === 0 ? (
            <circle cx="80" cy="80" r={raio} fill="none" stroke="var(--linha)" strokeWidth={espessura} />
          ) : (
            fatias.map((f, i) => {
              const comp = (f.valor / total) * circ
              const el = (
                <circle
                  key={f.nome}
                  cx="80"
                  cy="80"
                  r={raio}
                  fill="none"
                  stroke={f.cor}
                  strokeWidth={ativo === i ? espessura + 4 : espessura}
                  strokeDasharray={`${Math.max(0, comp - respiro)} ${circ}`}
                  strokeDashoffset={-deslocamento}
                  opacity={ativo !== null && ativo !== i ? 0.35 : 1}
                  onMouseEnter={() => setAtivo(i)}
                  onMouseLeave={() => setAtivo(null)}
                />
              )
              deslocamento += comp
              return el
            })
          )}
        </g>
        <text x="80" y="74" textAnchor="middle" className="rosca-rotulo">
          {ativo !== null ? fatias[ativo].nome.slice(0, 16) : 'por mês'}
        </text>
        <text x="80" y="94" textAnchor="middle" className="rosca-valor">
          {brl(ativo !== null ? fatias[ativo].valor : total).replace(',00', '')}
        </text>
      </svg>
      <ul className="rosca-legenda">
        {fatias.map((f, i) => (
          <li key={f.nome} onMouseEnter={() => setAtivo(i)} onMouseLeave={() => setAtivo(null)} className={ativo === i ? 'ativo' : ''}>
            <i style={{ background: f.cor }} />
            <span className="rosca-nome">
              {f.nome}
              <small>{f.alunos === 1 ? '1 aluno' : `${f.alunos} alunos`}</small>
            </span>
            <span className="rosca-num">
              {brl(f.valor)}
              <small>{total > 0 ? `${Math.round((f.valor / total) * 100)}%` : ''}</small>
            </span>
          </li>
        ))}
      </ul>
    </div>
  )
}
