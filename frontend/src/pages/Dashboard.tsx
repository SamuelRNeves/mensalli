import { useQuery } from '@tanstack/react-query'
import { Link } from 'react-router-dom'
import { useAuth } from '../auth/AuthContext'
import { Erro, PageHeader, Vazio } from '../components/ui'
import { api } from '../lib/api'
import { brl, competencia, data, telefone } from '../lib/format'
import type { Configuracao, Dashboard as DashboardData } from '../types'

export function Dashboard() {
  const { usuario } = useAuth()
  const dash = useQuery({ queryKey: ['dashboard'], queryFn: () => api<DashboardData>('/dashboard') })
  const config = useQuery({ queryKey: ['configuracao'], queryFn: () => api<Configuracao>('/configuracao') })
  const d = dash.data

  return (
    <>
      <PageHeader
        titulo={`Olá, ${usuario?.nome.split(' ')[0] ?? ''}`}
        subtitulo={d ? `Resumo de ${competencia(d.competencia)}` : 'Carregando resumo…'}
      />

      {config.data && !config.data.asaasConfigurado && (
        <div className="alert alert-info">
          Você está no <strong>modo manual</strong>: as cobranças são geradas, mas sem link de Pix/boleto.{' '}
          <Link to="/configuracoes">Conecte sua conta Asaas</Link> para cobrar e dar baixa automaticamente.
        </div>
      )}

      <Erro erro={dash.error} />

      <section className="kpis">
        <div className="kpi kpi-destaque">
          <span>Recebido no mês</span>
          <strong>{brl(d?.recebidoNoMes)}</strong>
        </div>
        <div className="kpi">
          <span>A receber no mês</span>
          <strong>{brl(d?.aReceberNoMes)}</strong>
        </div>
        <div className="kpi kpi-alerta">
          <span>Em atraso</span>
          <strong>{brl(d?.totalVencido)}</strong>
        </div>
        <div className="kpi">
          <span>Alunos ativos</span>
          <strong>{d?.alunosAtivos ?? '—'}</strong>
        </div>
      </section>

      <section className="card">
        <header className="card-header">
          <h2>Inadimplentes</h2>
          <Link to="/cobrancas?status=VENCIDA" className="link">
            Ver cobranças vencidas →
          </Link>
        </header>
        {d && d.inadimplentes.length === 0 ? (
          <Vazio>Ninguém em atraso. 🎉</Vazio>
        ) : (
          <table className="table">
            <thead>
              <tr>
                <th>Aluno</th>
                <th>Telefone</th>
                <th>Cobranças</th>
                <th>Atrasado desde</th>
                <th className="num">Total</th>
              </tr>
            </thead>
            <tbody>
              {d?.inadimplentes.map((i) => (
                <tr key={i.alunoId}>
                  <td>{i.nome}</td>
                  <td>{telefone(i.telefone)}</td>
                  <td>{i.cobrancas}</td>
                  <td>{data(i.vencimentoMaisAntigo)}</td>
                  <td className="num strong">{brl(i.total)}</td>
                </tr>
              ))}
            </tbody>
          </table>
        )}
      </section>
    </>
  )
}
