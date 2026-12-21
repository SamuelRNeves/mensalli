import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useMemo, useState } from 'react'
import { useSearchParams } from 'react-router-dom'
import { useAuth } from '../auth/AuthContext'
import { IconeSeta } from '../components/icones'
import { Cabecalho, Erro, Modal, Status, Vazio } from '../components/ui'
import { api } from '../lib/api'
import { brl, competencia, data, dataExtrato, linkWhatsApp } from '../lib/format'
import { useMobile } from '../lib/useMobile'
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

  const mobile = useMobile()
  const [selecionada, setSelecionada] = useState<Cobranca | null>(null)

  type AcaoCobranca = { rotulo: string; href?: string; executar?: () => void; tom?: 'forte' | 'discreta' }

  /** Ações da cobrança — as mesmas na linha do extrato (computador) e na folha de ações (celular). */
  function acoesDaCobranca(c: Cobranca): AcaoCobranca[] {
    const aberta = c.status === 'PENDENTE' || c.status === 'VENCIDA'
    const lista: AcaoCobranca[] = []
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
    if (wa) lista.push({ rotulo: 'WhatsApp', href: wa, tom: 'forte' })
    if (c.linkPagamento) lista.push({ rotulo: 'Fatura', href: c.linkPagamento })
    if (aberta && c.erroIntegracao)
      lista.push({ rotulo: 'Tentar de novo', executar: () => acao.mutate({ id: c.id, tipo: 'sincronizar' }) })
    if (aberta) {
      lista.push({ rotulo: 'Registrar pagamento', executar: () => confirmar(c, 'pagar-manual') })
      lista.push({ rotulo: 'Cancelar', executar: () => confirmar(c, 'cancelar'), tom: 'discreta' })
    }
    return lista
  }

  // Textos mais completos para os botões grandes da folha de ações no celular
  const ROTULO_FOLHA: Record<string, string> = {
    WhatsApp: 'Cobrar no WhatsApp',
    Fatura: 'Abrir fatura (Pix e boleto)',
    'Tentar de novo': 'Gerar link de pagamento de novo',
    'Registrar pagamento': 'Registrar pagamento recebido por fora',
    Cancelar: 'Cancelar cobrança',
  }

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
                  const valor = (
                    <span className={`extrato-valor ${c.status === 'VENCIDA' ? 'valor-atraso' : ''}`}>{brl(c.valor)}</span>
                  )
                  if (mobile) {
                    return (
                      <li key={c.id}>
                        <button className={`extrato-linha extrato-toque ${aberta ? '' : 'fechada'}`} onClick={() => setSelecionada(c)}>
                          <span className="extrato-info">
                            <span className="extrato-nome">{c.aluno}</span>
                            <Status status={c.status} />
                            {aberta && c.erroIntegracao && <span className="extrato-alerta">Sem link de pagamento</span>}
                          </span>
                          {valor}
                          <span className="cartao-seta">
                            <IconeSeta />
                          </span>
                        </button>
                      </li>
                    )
                  }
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
                      {valor}
                      <div className="extrato-acoes">
                        {acoesDaCobranca(c).map((ac) =>
                          ac.href ? (
                            <a key={ac.rotulo} className="acao" href={ac.href} target="_blank" rel="noreferrer">
                              {ac.rotulo}
                            </a>
                          ) : (
                            <button key={ac.rotulo} className={ac.tom === 'discreta' ? 'acao acao-discreta' : 'acao'} onClick={ac.executar}>
                              {ac.rotulo}
                            </button>
                          ),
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

      <Modal titulo={selecionada?.aluno ?? ''} aberto={selecionada !== null} onFechar={() => setSelecionada(null)}>
        {selecionada && (
          <>
            <p className="folha-valor">{brl(selecionada.valor)}</p>
            <dl className="folha-dados">
              <div>
                <dt>Situação</dt>
                <dd>
                  <Status status={selecionada.status} />
                </dd>
              </div>
              <div>
                <dt>Vencimento</dt>
                <dd>{data(selecionada.vencimento)}</dd>
              </div>
              <div>
                <dt>Referência</dt>
                <dd>Mensalidade de {competencia(selecionada.competencia)}</dd>
              </div>
              {selecionada.pagoEm && (
                <div>
                  <dt>Pago em</dt>
                  <dd>
                    {data(selecionada.pagoEm)}
                    {selecionada.pagamentoManual ? ', registrado manualmente' : ''}
                  </dd>
                </div>
              )}
              {selecionada.erroIntegracao && (
                <div>
                  <dt>Aviso</dt>
                  <dd className="extrato-alerta-texto">{selecionada.erroIntegracao}</dd>
                </div>
              )}
            </dl>
            <div className="folha-lista">
              {acoesDaCobranca(selecionada).map((ac) => {
                const classe =
                  ac.tom === 'forte' ? 'folha-item folha-item-forte' : ac.tom === 'discreta' ? 'folha-item folha-item-perigo' : 'folha-item'
                return ac.href ? (
                  <a key={ac.rotulo} className={classe} href={ac.href} target="_blank" rel="noreferrer">
                    {ROTULO_FOLHA[ac.rotulo] ?? ac.rotulo}
                  </a>
                ) : (
                  <button
                    key={ac.rotulo}
                    className={classe}
                    onClick={() => {
                      setSelecionada(null)
                      ac.executar?.()
                    }}
                  >
                    {ROTULO_FOLHA[ac.rotulo] ?? ac.rotulo}
                  </button>
                )
              })}
              {acoesDaCobranca(selecionada).length === 0 && <p className="suave">Nenhuma ação disponível para esta cobrança.</p>}
            </div>
          </>
        )}
      </Modal>
    </>
  )
}
