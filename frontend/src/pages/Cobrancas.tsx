import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useSearchParams } from 'react-router-dom'
import { useAuth } from '../auth/AuthContext'
import { Erro, PageHeader, StatusBadge, Vazio } from '../components/ui'
import { api } from '../lib/api'
import { brl, competencia, data, linkWhatsApp } from '../lib/format'
import type { Cobranca, ResultadoGeracao, StatusCobranca } from '../types'

const FILTROS: { valor: '' | StatusCobranca; rotulo: string }[] = [
  { valor: '', rotulo: 'Todas' },
  { valor: 'PENDENTE', rotulo: 'Pendentes' },
  { valor: 'VENCIDA', rotulo: 'Vencidas' },
  { valor: 'PAGA', rotulo: 'Pagas' },
  { valor: 'CANCELADA', rotulo: 'Canceladas' },
]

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
    mutationFn: ({ id, tipo }: { id: string; tipo: 'pagar-manual' | 'cancelar' | 'sincronizar' }) =>
      api<Cobranca>(`/cobrancas/${id}/${tipo}`, { method: 'POST' }),
    onSuccess: invalidar,
  })

  const gerar = useMutation({
    mutationFn: () => api<ResultadoGeracao>('/cobrancas/gerar', { method: 'POST' }),
    onSuccess: invalidar,
  })

  function confirmar(c: Cobranca, tipo: 'pagar-manual' | 'cancelar') {
    const msg =
      tipo === 'pagar-manual'
        ? `Dar baixa manual na cobrança de ${c.aluno} (${brl(c.valor)})? Use quando o aluno pagou por fora.`
        : `Cancelar a cobrança de ${c.aluno} (${brl(c.valor)})?`
    if (window.confirm(msg)) acao.mutate({ id: c.id, tipo })
  }

  return (
    <>
      <PageHeader
        titulo="Cobranças"
        subtitulo="Do mês passado ao próximo mês"
        acoes={
          <button className="btn" onClick={() => gerar.mutate()} disabled={gerar.isPending}>
            {gerar.isPending ? 'Gerando…' : 'Gerar cobranças agora'}
          </button>
        }
      />

      {gerar.data && (
        <p className="alert alert-ok">
          {gerar.data.geradas} cobrança(s) gerada(s), {gerar.data.enviadasAsaas} enviada(s) ao Asaas,{' '}
          {gerar.data.vencidasMarcadas} marcada(s) como vencida(s).
        </p>
      )}
      <Erro erro={lista.error ?? acao.error ?? gerar.error} />

      <div className="tabs">
        {FILTROS.map((f) => (
          <button
            key={f.valor}
            className={status === f.valor ? 'tab active' : 'tab'}
            onClick={() => setParams(f.valor ? { status: f.valor } : {})}
          >
            {f.rotulo}
          </button>
        ))}
      </div>

      <section className="card">
        {lista.data?.length === 0 ? (
          <Vazio>
            Nenhuma cobrança aqui. As cobranças são criadas automaticamente alguns dias antes do vencimento de cada
            assinatura.
          </Vazio>
        ) : (
          <table className="table">
            <thead>
              <tr>
                <th>Aluno</th>
                <th>Referência</th>
                <th>Vencimento</th>
                <th className="num">Valor</th>
                <th>Status</th>
                <th className="acoes">Ações</th>
              </tr>
            </thead>
            <tbody>
              {lista.data?.map((c) => {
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
                  <tr key={c.id}>
                    <td>
                      {c.aluno}
                      {c.erroIntegracao && (
                        <span className="erro-integracao" title={c.erroIntegracao}>
                          ⚠ sem link: {c.erroIntegracao}
                        </span>
                      )}
                    </td>
                    <td>{competencia(c.competencia)}</td>
                    <td>{data(c.vencimento)}</td>
                    <td className="num strong">{brl(c.valor)}</td>
                    <td>
                      <StatusBadge status={c.status} />
                      {c.pagamentoManual && <span className="muted small"> manual</span>}
                    </td>
                    <td className="acoes">
                      {c.linkPagamento && (
                        <a className="btn btn-sm" href={c.linkPagamento} target="_blank" rel="noreferrer">
                          Fatura
                        </a>
                      )}
                      {wa && (
                        <a className="btn btn-sm btn-wa" href={wa} target="_blank" rel="noreferrer">
                          WhatsApp
                        </a>
                      )}
                      {aberta && c.erroIntegracao && (
                        <button className="btn btn-sm" onClick={() => acao.mutate({ id: c.id, tipo: 'sincronizar' })}>
                          Reenviar
                        </button>
                      )}
                      {aberta && (
                        <>
                          <button className="btn btn-sm" onClick={() => confirmar(c, 'pagar-manual')}>
                            Dar baixa
                          </button>
                          <button className="btn btn-sm btn-ghost" onClick={() => confirmar(c, 'cancelar')}>
                            Cancelar
                          </button>
                        </>
                      )}
                    </td>
                  </tr>
                )
              })}
            </tbody>
          </table>
        )}
      </section>
    </>
  )
}
