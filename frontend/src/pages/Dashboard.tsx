import { useQuery } from '@tanstack/react-query'
import { Link } from 'react-router-dom'
import { useAuth } from '../auth/AuthContext'
import { BarrasMensais, RoscaPlanos } from '../components/graficos'
import { Erro, Vazio } from '../components/ui'
import { api } from '../lib/api'
import { brl, competencia, data, hojeISO, linkWhatsAppAtraso, nomeMes, somarDias } from '../lib/format'
import type { Cobranca, Configuracao, Dashboard as DashboardData } from '../types'

const JANELA_DIAS = 7

export function Dashboard() {
  const { usuario } = useAuth()
  const dash = useQuery({ queryKey: ['dashboard'], queryFn: () => api<DashboardData>('/dashboard') })
  const config = useQuery({ queryKey: ['configuracao'], queryFn: () => api<Configuracao>('/configuracao') })
  const pendentes = useQuery({
    queryKey: ['cobrancas', 'PENDENTE'],
    queryFn: () => api<Cobranca[]>('/cobrancas?status=PENDENTE'),
  })

  const d = dash.data
  const hoje = hojeISO()
  const limite = somarDias(hoje, JANELA_DIAS)
  const proximas = (pendentes.data ?? []).filter((c) => c.vencimento >= hoje && c.vencimento <= limite)

  const recebido = Number(d?.recebidoNoMes ?? 0)
  const aReceber = Number(d?.aReceberNoMes ?? 0)
  const atraso = Number(d?.totalVencido ?? 0)
  const previsto = recebido + aReceber + atraso
  const pct = (v: number) => (previsto > 0 ? (v / previsto) * 100 : 0)
  const mes = d ? nomeMes(d.competencia) : ''

  return (
    <>
      {config.data && !config.data.asaasConfigurado && (
        <div className="aviso aviso-info">
          <span>
            As cobranças estão sendo geradas sem link de pagamento. Conecte sua conta Asaas para enviar Pix e boleto e dar
            baixa automática.
          </span>
          <Link to="/configuracoes" className="btn btn-sec btn-p">
            Conectar Asaas
          </Link>
        </div>
      )}
      <Erro erro={dash.error} />

      <section className="resumo" aria-label={`Resumo de ${mes}`}>
        <div className="resumo-principal">
          <p className="resumo-rotulo">Recebido em {mes}</p>
          <p className="resumo-valor">{brl(recebido)}</p>
          <p className="resumo-sub">
            de {brl(previsto)} previstos para o mês
          </p>

          <div
            className="composicao"
            role="img"
            aria-label={`Recebido ${brl(recebido)}, a receber ${brl(aReceber)}, em atraso ${brl(atraso)}`}
          >
            {previsto === 0 ? (
              <span className="composicao-vazia" />
            ) : (
              <>
                <span className="seg seg-pago" style={{ width: `${pct(recebido)}%` }} />
                <span className="seg seg-aberto" style={{ width: `${pct(aReceber)}%` }} />
                <span className="seg seg-atraso" style={{ width: `${pct(atraso)}%` }} />
              </>
            )}
          </div>
          <dl className="legenda">
            <div>
              <dt>
                <i className="ponto ponto-pago" /> Recebido
              </dt>
              <dd>{brl(recebido)}</dd>
            </div>
            <div>
              <dt>
                <i className="ponto ponto-aberto" /> A receber em {mes}
              </dt>
              <dd>{brl(aReceber)}</dd>
            </div>
            <div>
              <dt>
                <i className="ponto ponto-atraso" /> Em atraso
              </dt>
              <dd>{brl(atraso)}</dd>
            </div>
          </dl>
        </div>

        <dl className="resumo-lateral">
          <div>
            <dt>Alunos ativos</dt>
            <dd>{d?.alunosAtivos ?? '–'}</dd>
          </div>
          <div>
            <dt>Inadimplência</dt>
            <dd>{previsto > 0 ? `${pct(atraso).toFixed(1).replace('.', ',')}%` : '–'}</dd>
          </div>
          <div>
            <dt>Receita mensal dos planos</dt>
            <dd>{d ? brl(d.receitaMensalPrevista) : '–'}</dd>
          </div>
        </dl>
      </section>

      {/* Atalhos para quem está na academia com o celular na mão (só aparecem no celular) */}
      <nav className="atalhos" aria-label="Ações rápidas">
        <Link to="/cobrancas?status=VENCIDA" className="atalho">
          <strong>{d?.inadimplentes.length ?? 0}</strong>
          Cobrar atrasados
        </Link>
        <Link to="/cobrancas?status=PENDENTE" className="atalho">
          <strong>{pendentes.data?.length ?? 0}</strong>
          Registrar pagamento
        </Link>
        <Link to="/alunos?novo=1" className="atalho">
          <strong>+</strong>
          Novo aluno
        </Link>
      </nav>

      <div className="colunas colunas-graficos">
        <section className="painel">
          <header className="painel-topo">
            <h2>Mensalidades dos últimos 6 meses</h2>
          </header>
          <div className="painel-corpo">{d && <BarrasMensais dados={d.historico} />}</div>
        </section>
        <section className="painel">
          <header className="painel-topo">
            <h2>Receita por plano</h2>
            <Link to="/planos" className="link">
              Planos
            </Link>
          </header>
          <div className="painel-corpo">
            {d && d.receitaPorPlano.length === 0 ? (
              <Vazio titulo="Nenhum aluno com plano ativo">Vincule alunos a planos para ver de onde vem sua receita.</Vazio>
            ) : (
              d && <RoscaPlanos dados={d.receitaPorPlano} />
            )}
          </div>
        </section>
      </div>

      <div className="colunas">
        <section className="painel">
          <header className="painel-topo">
            <h2>Em atraso{d && d.inadimplentes.length > 0 ? ` (${d.inadimplentes.length})` : ''}</h2>
            {d && d.inadimplentes.length > 0 && (
              <Link to="/cobrancas?status=VENCIDA" className="link">
                Ver cobranças
              </Link>
            )}
          </header>
          {d && d.inadimplentes.length === 0 ? (
            <Vazio titulo="Nenhum aluno em atraso">Quando uma mensalidade vencer sem pagamento, o aluno aparece aqui.</Vazio>
          ) : (
            <ul className="lista">
              {d?.inadimplentes.map((i) => {
                const wa = linkWhatsAppAtraso({
                  telefone: i.telefone,
                  aluno: i.nome,
                  total: i.total,
                  cobrancas: i.cobrancas,
                  desde: i.vencimentoMaisAntigo,
                  negocio: usuario?.nomeNegocio ?? '',
                })
                return (
                  <li key={i.alunoId} className="lista-item">
                    <div className="lista-info">
                      <span className="lista-nome">{i.nome}</span>
                      <span className="lista-meta">
                        {i.cobrancas === 1 ? '1 mensalidade' : `${i.cobrancas} mensalidades`}, desde {data(i.vencimentoMaisAntigo)}
                      </span>
                    </div>
                    <span className="lista-valor valor-atraso">{brl(i.total)}</span>
                    {wa ? (
                      <a className="btn btn-sec btn-p" href={wa} target="_blank" rel="noreferrer">
                        Cobrar no WhatsApp
                      </a>
                    ) : (
                      <span className="lista-meta">sem telefone</span>
                    )}
                  </li>
                )
              })}
            </ul>
          )}
        </section>

        <section className="painel">
          <header className="painel-topo">
            <h2>Vence nos próximos {JANELA_DIAS} dias</h2>
            {proximas.length > 0 && (
              <span className="painel-total">{brl(proximas.reduce((s, c) => s + Number(c.valor), 0))}</span>
            )}
          </header>
          {pendentes.data && proximas.length === 0 ? (
            <Vazio titulo="Nada vencendo esta semana" />
          ) : (
            <ul className="lista">
              {proximas.map((c) => (
                <li key={c.id} className="lista-item">
                  <span className="lista-data">
                    <strong>{c.vencimento.slice(8, 10)}</strong>
                    {competencia(c.vencimento.slice(0, 7)).split('/')[0]}
                  </span>
                  <div className="lista-info">
                    <span className="lista-nome">{c.aluno}</span>
                    <span className="lista-meta">{c.linkPagamento ? 'Fatura enviada' : 'Sem link de pagamento'}</span>
                  </div>
                  <span className="lista-valor">{brl(c.valor)}</span>
                </li>
              ))}
            </ul>
          )}
        </section>
      </div>
    </>
  )
}
