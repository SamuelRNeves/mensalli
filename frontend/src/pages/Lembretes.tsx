import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { Cabecalho, Erro, Modal, Vazio } from '../components/ui'
import { api } from '../lib/api'
import { useMobile } from '../lib/useMobile'
import type { EtapaLembrete, HistoricoLembrete, Regua } from '../types'

type Config = Omit<Regua, 'envioReal' | 'alunosSemEmail'>

const NOME_ETAPA: Record<EtapaLembrete, string> = {
  ANTES: 'Lembrete antes do vencimento',
  NO_DIA: 'No dia do vencimento',
  ATRASO_1: 'Primeiro aviso de atraso',
  ATRASO_2: 'Segundo aviso de atraso',
  RECIBO: 'Recibo de pagamento',
}

const STATUS: Record<HistoricoLembrete['status'], { rotulo: string; classe: string }> = {
  ENVIADO: { rotulo: 'Enviado', classe: 'status-paga' },
  SIMULADO: { rotulo: 'Simulado', classe: 'status-cancelada' },
  FALHOU: { rotulo: 'Falhou', classe: 'status-vencida' },
  PENDENTE: { rotulo: 'Enviando', classe: 'status-pendente' },
}

function Chave({ ligada, onChange, rotulo }: { ligada: boolean; onChange: (v: boolean) => void; rotulo: string }) {
  return (
    <button type="button" role="switch" aria-checked={ligada} aria-label={rotulo} className="chave" onClick={() => onChange(!ligada)}>
      <span />
    </button>
  )
}

function Dias({ valor, onChange, max, rotulo }: { valor: number; onChange: (v: number) => void; max: number; rotulo: string }) {
  return (
    <input
      type="number"
      className="dias"
      min={1}
      max={max}
      value={valor}
      aria-label={rotulo}
      onChange={(e) => onChange(Math.min(max, Math.max(1, Number(e.target.value) || 1)))}
    />
  )
}

function dataHora(iso: string) {
  const d = new Date(iso)
  return d.toLocaleString('pt-BR', { day: '2-digit', month: '2-digit', hour: '2-digit', minute: '2-digit' })
}

export function Lembretes() {
  const qc = useQueryClient()
  const regua = useQuery({ queryKey: ['regua'], queryFn: () => api<Regua>('/regua') })
  const historico = useQuery({ queryKey: ['regua', 'historico'], queryFn: () => api<HistoricoLembrete[]>('/regua/historico') })

  const mobile = useMobile()
  const [cfg, setCfg] = useState<Config | null>(null)
  const [previa, setPrevia] = useState<EtapaLembrete | null>(null)

  useEffect(() => {
    if (regua.data) {
      const { envioReal: _e, alunosSemEmail: _a, ...resto } = regua.data
      setCfg(resto)
    }
  }, [regua.data])

  const salvar = useMutation({
    mutationFn: (c: Config) => api<Regua>('/regua', { method: 'PUT', body: c }),
    onSuccess: (r) => qc.setQueryData(['regua'], r),
  })

  const conteudoPrevia = useQuery({
    queryKey: ['regua', 'previa', previa],
    queryFn: () => api<{ assunto: string; html: string }>(`/regua/previa?etapa=${previa}`),
    enabled: previa !== null,
  })

  const teste = useMutation({
    mutationFn: (etapa: EtapaLembrete) =>
      api<{ para: string; resultado: 'ENVIADO' | 'SIMULADO' }>(`/regua/teste?etapa=${etapa}`, { method: 'POST' }),
  })

  const r = regua.data
  const alterado =
    cfg !== null && r !== undefined && (Object.keys(cfg) as (keyof Config)[]).some((k) => cfg[k] !== r[k])
  const set = <K extends keyof Config>(k: K, v: Config[K]) => cfg && setCfg({ ...cfg, [k]: v })

  // Cada etapa da régua, em ordem cronológica
  const etapas: { etapa: EtapaLembrete; ligada: boolean; ligar: (v: boolean) => void; quando: React.ReactNode }[] = cfg
    ? [
        {
          etapa: 'ANTES',
          ligada: cfg.diasAntes > 0,
          ligar: (v) => set('diasAntes', v ? 3 : 0),
          quando:
            cfg.diasAntes > 0 ? (
              <>
                <Dias valor={cfg.diasAntes} max={15} onChange={(v) => set('diasAntes', v)} rotulo="Dias antes do vencimento" /> dias antes
              </>
            ) : (
              'Desligado'
            ),
        },
        {
          etapa: 'NO_DIA',
          ligada: cfg.noDia,
          ligar: (v) => set('noDia', v),
          quando: cfg.noDia ? 'Na manhã do vencimento' : 'Desligado',
        },
        {
          etapa: 'ATRASO_1',
          ligada: cfg.atrasoDias1 > 0,
          ligar: (v) => set('atrasoDias1', v ? 3 : 0),
          quando:
            cfg.atrasoDias1 > 0 ? (
              <>
                <Dias valor={cfg.atrasoDias1} max={30} onChange={(v) => set('atrasoDias1', v)} rotulo="Dias depois do vencimento" />{' '}
                dias depois, se não tiver pago
              </>
            ) : (
              'Desligado'
            ),
        },
        {
          etapa: 'ATRASO_2',
          ligada: cfg.atrasoDias2 > 0,
          ligar: (v) => set('atrasoDias2', v ? Math.max(7, cfg.atrasoDias1 + 1) : 0),
          quando:
            cfg.atrasoDias2 > 0 ? (
              <>
                <Dias valor={cfg.atrasoDias2} max={60} onChange={(v) => set('atrasoDias2', v)} rotulo="Dias depois do vencimento" />{' '}
                dias depois, se ainda estiver em aberto
              </>
            ) : (
              'Desligado'
            ),
        },
        {
          etapa: 'RECIBO',
          ligada: cfg.recibo,
          ligar: (v) => set('recibo', v),
          quando: cfg.recibo ? 'Assim que o pagamento é confirmado' : 'Desligado',
        },
      ]
    : []

  return (
    <>
      <Cabecalho
        titulo="Lembretes automáticos"
        descricao="E-mails que saem sozinhos para o aluno, antes e depois do vencimento"
      />
      <Erro erro={regua.error ?? salvar.error} />

      {r && !r.envioReal && (
        <div className="aviso aviso-info">
          <span>
            Modo de teste: os lembretes aparecem no histórico, mas ainda não saem para os alunos. O envio real começa
            quando o servidor de e-mail for configurado na publicação do sistema.
          </span>
        </div>
      )}
      {r && r.alunosSemEmail > 0 && (
        <div className="aviso aviso-alerta">
          <span>
            {r.alunosSemEmail === 1 ? '1 aluno ativo está' : `${r.alunosSemEmail} alunos ativos estão`} sem e-mail e não{' '}
            {r.alunosSemEmail === 1 ? 'recebe' : 'recebem'} lembretes.
          </span>
          <Link to="/alunos" className="btn btn-sec btn-p">
            Ver alunos
          </Link>
        </div>
      )}

      {cfg && (
        <section className="painel">
          <header className="painel-topo">
            <h2>Régua de cobrança</h2>
            <label className="chave-rotulo">
              {cfg.ativa ? 'Ligada' : 'Desligada'}
              <Chave ligada={cfg.ativa} onChange={(v) => set('ativa', v)} rotulo="Ligar ou desligar todos os lembretes" />
            </label>
          </header>

          <ol className={cfg.ativa ? 'regua' : 'regua regua-desligada'}>
            {etapas.map((e) => (
              <li key={e.etapa} className={e.ligada ? 'regua-etapa' : 'regua-etapa desligada'}>
                <span className="regua-marco" aria-hidden="true" />
                <div className="regua-texto">
                  <strong>{NOME_ETAPA[e.etapa]}</strong>
                  <span className="regua-quando">{e.quando}</span>
                </div>
                <button className="acao" onClick={() => setPrevia(e.etapa)}>
                  Ver e-mail
                </button>
                <Chave ligada={e.ligada} onChange={e.ligar} rotulo={`Ligar ${NOME_ETAPA[e.etapa]}`} />
              </li>
            ))}
          </ol>

          <footer className="painel-rodape">
            <span className="suave">
              {salvar.isSuccess && !alterado ? 'Régua salva.' : 'Os lembretes saem todos os dias às 8h, horário de Brasília.'}
            </span>
            <button className="btn btn-pri" disabled={!alterado || salvar.isPending} onClick={() => salvar.mutate(cfg)}>
              {salvar.isPending ? 'Salvando…' : 'Salvar régua'}
            </button>
          </footer>
        </section>
      )}

      <section className="painel painel-tabela">
        <header className="painel-topo">
          <h2>Últimos envios</h2>
        </header>
        {historico.data?.length === 0 ? (
          <Vazio titulo="Nenhum lembrete enviado ainda">
            Os envios aparecem aqui conforme os vencimentos chegam e os pagamentos são confirmados.
          </Vazio>
        ) : mobile ? (
          <ul className="lista">
            {historico.data?.map((h) => (
              <li key={h.id} className="lista-item">
                <div className="lista-info">
                  <span className="lista-nome">{h.aluno}</span>
                  <span className="lista-meta">
                    {NOME_ETAPA[h.etapa]}, {dataHora(h.enviadoEm)}
                  </span>
                </div>
                <span className={`status ${STATUS[h.status].classe}`}>{STATUS[h.status].rotulo}</span>
              </li>
            ))}
          </ul>
        ) : (
          <table className="tabela">
            <thead>
              <tr>
                <th>Quando</th>
                <th>Aluno</th>
                <th>Lembrete</th>
                <th>Para</th>
                <th>Situação</th>
              </tr>
            </thead>
            <tbody>
              {historico.data?.map((h) => (
                <tr key={h.id}>
                  <td className="nowrap">{dataHora(h.enviadoEm)}</td>
                  <td>{h.aluno}</td>
                  <td>{NOME_ETAPA[h.etapa]}</td>
                  <td className="suave">{h.destino}</td>
                  <td title={h.erro ?? undefined}>
                    <span className={`status ${STATUS[h.status].classe}`}>{STATUS[h.status].rotulo}</span>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        )}
      </section>

      <Modal
        titulo={previa ? NOME_ETAPA[previa] : ''}
        aberto={previa !== null}
        onFechar={() => {
          setPrevia(null)
          teste.reset()
        }}
      >
        {conteudoPrevia.data && (
          <>
            <p className="previa-assunto">
              <span className="suave">Assunto:</span> {conteudoPrevia.data.assunto}
            </p>
            <iframe className="previa-email" title="Prévia do e-mail" srcDoc={conteudoPrevia.data.html} sandbox="" />
            <p className="suave previa-nota">Exemplo com dados fictícios. O aluno recebe com o nome, o valor e o link dele.</p>
          </>
        )}
        <Erro erro={conteudoPrevia.error ?? teste.error} />
        {teste.data ? (
          <p className="aviso aviso-ok">
            {teste.data.resultado === 'ENVIADO'
              ? `Enviado para ${teste.data.para}. Confira sua caixa de entrada.`
              : `Modo de teste: o e-mail para ${teste.data.para} foi registrado no log do servidor, mas não saiu.`}
          </p>
        ) : (
          previa && (
            <button className="btn btn-sec btn-largo" disabled={teste.isPending} onClick={() => teste.mutate(previa)}>
              {teste.isPending ? 'Enviando…' : 'Enviar este exemplo para meu e-mail'}
            </button>
          )
        )}
      </Modal>
    </>
  )
}
