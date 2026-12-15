import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useMemo } from 'react'
import { useSearchParams } from 'react-router-dom'
import { useAuth } from '../auth/AuthContext'
import { Cabecalho, Erro, Status, Vazio } from '../components/ui'
import { api } from '../lib/api'
import { brl, competencia, dataExtrato, linkWhatsApp } from '../lib/format'
import type { Cobranca, ResultadoGeracao, StatusCobranca } from '../types'

const FILTROS: { valor: '' | StatusCobranca; rotulo: string }[] = [
  { valor: '', rotulo: 'Todas' },
  { valor: 'PENDENTE', rotulo: 'A vencer' },
  { valor: 'VENCIDA', rotulo: 'Em atraso' },
  { valor: 'PAGA', rotulo: 'Pagas' },
  { valor: 'CANCELADA', rotulo: 'Canceladas' },
]

type Acao = 'pagar-manual' | 'cancelar' | 'sincronizar'

export function Cobrancas() {
  const { usuario } = useAuth()
  const [params, setParams] = useSearchParams()
  const status = (params.get('status') ?? '') as '' | StatusCobranca
  const qc = useQueryClient()

  const lista = useQuery({
    queryKey: ['cobrancas', status],
    queryFn: () => api<Cobranca[]>(`/cobrancas${status ? `?status=${status}` : ''}`),
  })

  const invalidar = () => {
    qc.invalidateQueries({ queryKey: ['cobrancas'] })
    qc.invalidateQueries({ queryKey: ['dashboard'] })
  }

  const acao = useMutation({
    mutationFn: ({ id, tipo }: { id: string; tipo: Acao }) => api<Cobranca>(`/cobrancas/${id}/${tipo}`, { method: 'POST' }),
    onSuccess: invalidar,
  })

  const gerar = useMutation({
    mutationFn: () => api<ResultadoGeracao>('/cobrancas/gerar', { method: 'POST' }),
    onSuccess: invalidar,
  })

  // Agrupa por data de vencimento, como num extrato bancário
  const grupos = useMemo(() => {
    const mapa = new Map<string, Cobranca[]>()
    for (const c of lista.data ?? []) {
      const g = mapa.get(c.vencimento) ?? []
      g.push(c)
      mapa.set(c.vencimento, g)
    }
    return [...mapa.entries()].sort(([a], [b]) => b.localeCompare(a))
  }, [lista.data])

  const total = (lista.data ?? []).reduce((s, c) => s + Number(c.valor), 0)

  function confirmar(c: Cobranca, tipo: 'pagar-manual' | 'cancelar') {
    const msg =
      tipo === 'pagar-manual'
        ? `Registrar o pagamento de ${c.aluno} (${brl(c.valor)}) feito fora do Asaas, como dinheiro ou Pix direto?`
        : `Cancelar a cobrança de ${c.aluno} (${brl(c.valor)})? Se houver fatura no Asaas, ela também será cancelada.`
    if (window.confirm(msg)) acao.mutate({ id: c.id, tipo })
  }

  return (
    <>
      <Cabecalho
        titulo="Cobranças"
        descricao="Vencimentos do mês passado até o fim do próximo mês"
        acoes={
          <button className="btn btn-sec" onClick={() => gerar.mutate()} disabled={gerar.isPending}>
            {gerar.isPending ? 'Gerando…' : 'Gerar cobranças agora'}
          </button>
        }
      />

      {gerar.data && (
        <p className="aviso aviso-ok" role="status">
          {gerar.data.geradas === 0
            ? 'Nenhuma cobrança nova para gerar. Tudo em dia.'
            : `${gerar.data.geradas} cobrança(s) gerada(s), ${gerar.data.enviadasAsaas} enviada(s) ao Asaas.`}
        </p>
      )}
      <Erro erro={lista.error ?? acao.error ?? gerar.error} />

      <div className="filtros" role="tablist" aria-label="Filtrar por situação">
        {FILTROS.map((f) => (
          <button
            key={f.valor}
            role="tab"
            aria-selected={status === f.valor}
            className={status === f.valor ? 'filtro ativo' : 'filtro'}
            onClick={() => setParams(f.valor ? { status: f.valor } : {})}
          >
            {f.rotulo}
          </button>
        ))}
        {lista.data && lista.data.length > 0 && (
          <span className="filtros-total">
            {lista.data.length} {lista.data.length === 1 ? 'cobrança' : 'cobranças'}, total de {brl(total)}
          </span>
        )}
      </div>

      <section className="extrato">
        {lista.data?.length === 0 ? (
          <Vazio titulo="Nenhuma cobrança neste filtro">
            As cobranças são criadas sozinhas alguns dias antes de cada vencimento. Para começar, vincule um aluno a um
            plano.
          </Vazio>
        ) : (
          grupos.map(([dia, itens]) => (
            <div key={dia} className="extrato-grupo">
              <h3 className="extrato-data">{dataExtrato(dia)}</h3>
              <ul>
                {itens.map((c) => {
                  const aberta = c.status === 'PENDENTE' || c.status === 'VENCIDA'
                  const wa = aberta
                    ? linkWhatsApp({
                        telefone: c.telefone,
                        aluno: c.aluno,
                        valor: c.valor,
                        vencimento: c.vencimento,
                        link: c.linkPagamento,
                        negocio: usuario?.nomeNegocio ?? '',
                      })
                    : null
                  return (
                    <li key={c.id} className={`extrato-linha ${aberta ? '' : 'fechada'}`}>
                      <div className="extrato-info">
                        <span className="extrato-nome">{c.aluno}</span>
                        <span className="extrato-meta">
                          Mensalidade de {competencia(c.competencia)}
                          {c.pagamentoManual && ', baixa manual'}
                        </span>
                        {aberta && c.erroIntegracao && (
                          <span className="extrato-alerta" title={c.erroIntegracao}>
                            Sem link de pagamento: {c.erroIntegracao}
                          </span>
                        )}
                      </div>
                      <Status status={c.status} />
                      <span className={`extrato-valor ${c.status === 'VENCIDA' ? 'valor-atraso' : ''}`}>{brl(c.valor)}</span>
                      <div className="extrato-acoes">
                        {wa && (
                          <a className="acao" href={wa} target="_blank" rel="noreferrer">
                            WhatsApp
                          </a>
                        )}
                        {c.linkPagamento && (
                          <a className="acao" href={c.linkPagamento} target="_blank" rel="noreferrer">
                            Fatura
                          </a>
                        )}
                        {aberta && c.erroIntegracao && (
                          <button className="acao" onClick={() => acao.mutate({ id: c.id, tipo: 'sincronizar' })}>
                            Tentar de novo
                          </button>
                        )}
                        {aberta && (
                          <>
                            <button className="acao" onClick={() => confirmar(c, 'pagar-manual')}>
                              Registrar pagamento
                            </button>
                            <button className="acao acao-discreta" onClick={() => confirmar(c, 'cancelar')}>
                              Cancelar
                            </button>
                          </>
                        )}
                      </div>
                    </li>
                  )
                })}
              </ul>
            </div>
          ))
        )}
      </section>
    </>
  )
}
