import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useEffect, useMemo, useState, type FormEvent } from 'react'
import { Link, useSearchParams } from 'react-router-dom'
import { useAuth } from '../auth/AuthContext'
import { IconeSeta } from '../components/icones'
import { LinkMatricula } from '../components/LinkMatricula'
import { Cabecalho, Erro, Modal, Vazio } from '../components/ui'
import { api } from '../lib/api'
import { brl, linkWhatsAppAtraso, telefone } from '../lib/format'
import { useMobile } from '../lib/useMobile'
import type { Aluno, FormaPagamento, Plano } from '../types'

type Aba = 'todos' | 'emDia' | 'emAtraso' | 'semPlano' | 'inativos'

const ABAS: { valor: Aba; rotulo: string }[] = [
  { valor: 'todos', rotulo: 'Todos' },
  { valor: 'emDia', rotulo: 'Em dia' },
  { valor: 'emAtraso', rotulo: 'Em atraso' },
  { valor: 'semPlano', rotulo: 'Sem plano' },
  { valor: 'inativos', rotulo: 'Inativos' },
]

function situacao(a: Aluno): Exclude<Aba, 'todos'> {
  if (!a.ativo) return 'inativos'
  if (a.emAtraso) return 'emAtraso'
  if (!a.assinatura) return 'semPlano'
  return 'emDia'
}

type FormAluno = { nome: string; cpf: string; email: string; telefone: string }
const VAZIO: FormAluno = { nome: '', cpf: '', email: '', telefone: '' }

function hojeISO() {
  const d = new Date()
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`
}

export function Alunos() {
  const qc = useQueryClient()
  const alunos = useQuery({ queryKey: ['alunos'], queryFn: () => api<Aluno[]>('/alunos') })
  const planos = useQuery({ queryKey: ['planos'], queryFn: () => api<Plano[]>('/planos') })

  const [busca, setBusca] = useState('')
  const [aba, setAba] = useState<Aba>('todos')
  const [editando, setEditando] = useState<Aluno | 'novo' | null>(null)
  const [form, setForm] = useState<FormAluno>(VAZIO)
  const [assinando, setAssinando] = useState<Aluno | null>(null)
  const [selecionado, setSelecionado] = useState<Aluno | null>(null)
  const [linkAberto, setLinkAberto] = useState(false)
  const mobile = useMobile()
  const { usuario } = useAuth()
  const [params, setParams] = useSearchParams()
  const [assinatura, setAssinatura] = useState({
    planoId: '',
    diaVencimento: 10,
    formaPagamento: 'INDEFINIDA' as FormaPagamento,
    inicio: hojeISO(),
  })

  const invalidar = () => {
    qc.invalidateQueries({ queryKey: ['alunos'] })
    qc.invalidateQueries({ queryKey: ['cobrancas'] })
    qc.invalidateQueries({ queryKey: ['dashboard'] })
  }

  const salvar = useMutation({
    mutationFn: (dados: FormAluno) =>
      editando && editando !== 'novo'
        ? api<Aluno>(`/alunos/${editando.id}`, { method: 'PUT', body: dados })
        : api<Aluno>('/alunos', { method: 'POST', body: dados }),
    onSuccess: () => {
      invalidar()
      setEditando(null)
    },
  })

  const assinar = useMutation({
    mutationFn: () => api('/assinaturas', { method: 'POST', body: { alunoId: assinando!.id, ...assinatura } }),
    onSuccess: () => {
      invalidar()
      setAssinando(null)
    },
  })

  const acao = useMutation({
    mutationFn: (path: string) => api(path, { method: 'POST' }),
    onSuccess: invalidar,
  })

  const contagem = useMemo(() => {
    const c: Record<Aba, number> = { todos: 0, emDia: 0, emAtraso: 0, semPlano: 0, inativos: 0 }
    for (const a of alunos.data ?? []) {
      c.todos++
      c[situacao(a)]++
    }
    return c
  }, [alunos.data])

  const filtrados = useMemo(() => {
    const q = busca.trim().toLowerCase()
    return (alunos.data ?? [])
      .filter((a) => aba === 'todos' || situacao(a) === aba)
      .filter((a) => !q || a.nome.toLowerCase().includes(q) || a.telefone?.includes(q.replace(/\D/g, '') || q))
  }, [alunos.data, busca, aba])

  const planosAtivos = (planos.data ?? []).filter((p) => p.ativo)

  useEffect(() => {
    if (params.get('novo') === '1') {
      abrirForm('novo')
      setParams({}, { replace: true })
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [params])

  type AcaoAluno = { rotulo: string; tom?: 'forte' | 'discreta'; executar: () => void }

  /** Ações disponíveis para o aluno — as mesmas na tabela (computador) e na folha de ações (celular). */
  function acoesDoAluno(a: Aluno): AcaoAluno[] {
    const lista: AcaoAluno[] = [{ rotulo: 'Editar dados', executar: () => abrirForm(a) }]
    if (a.ativo && !a.assinatura) lista.push({ rotulo: 'Vincular plano', tom: 'forte', executar: () => abrirAssinatura(a) })
    if (a.assinatura)
      lista.push({
        rotulo: 'Encerrar plano',
        tom: 'discreta',
        executar: () =>
          window.confirm(`Encerrar o plano de ${a.nome}? Novas cobranças deixam de ser geradas; as já emitidas continuam valendo.`) &&
          acao.mutate(`/assinaturas/${a.assinatura!.id}/cancelar`),
      })
    if (a.ativo && !a.assinatura)
      lista.push({ rotulo: 'Desativar aluno', tom: 'discreta', executar: () => acao.mutate(`/alunos/${a.id}/desativar`) })
    if (!a.ativo) lista.push({ rotulo: 'Reativar aluno', executar: () => acao.mutate(`/alunos/${a.id}/reativar`) })
    return lista
  }

  function abrirForm(a: Aluno | 'novo') {
    salvar.reset()
    setEditando(a)
    setForm(a === 'novo' ? VAZIO : { nome: a.nome, cpf: a.cpf ?? '', email: a.email ?? '', telefone: a.telefone ?? '' })
  }

  function abrirAssinatura(a: Aluno) {
    assinar.reset()
    setAssinando(a)
    setAssinatura((s) => ({ ...s, planoId: planosAtivos[0]?.id ?? '', inicio: hojeISO() }))
  }

  function submitAluno(e: FormEvent) {
    e.preventDefault()
    salvar.mutate(form)
  }

  function submitAssinatura(e: FormEvent) {
    e.preventDefault()
    assinar.mutate()
  }

  return (
    <>
      <Cabecalho
        titulo="Alunos"
        descricao={alunos.data ? `${alunos.data.filter((a) => a.ativo).length} alunos ativos` : undefined}
        acoes={
          <>
            <button className="btn btn-sec" onClick={() => setLinkAberto(true)}>
              Link de matrícula
            </button>
            <Link to="/alunos/importar" className="btn btn-sec esconder-celular">
              Importar planilha
            </Link>
            <button className="btn btn-pri" onClick={() => abrirForm('novo')}>
              Cadastrar aluno
            </button>
          </>
        }
      />
      <LinkMatricula aberto={linkAberto} onFechar={() => setLinkAberto(false)} />
      <Erro erro={alunos.error ?? acao.error} />

      <div className="filtros filtros-com-busca">
        <div className="filtros-abas" role="tablist" aria-label="Filtrar alunos">
        {ABAS.map((t) => (
          <button
            key={t.valor}
            role="tab"
            aria-selected={aba === t.valor}
            className={aba === t.valor ? 'filtro ativo' : 'filtro'}
            onClick={() => setAba(t.valor)}
          >
            {t.rotulo}
            <span className={t.valor === 'emAtraso' && contagem.emAtraso > 0 ? 'contador contador-alerta' : 'contador'}>
              {contagem[t.valor]}
            </span>
          </button>
        ))}
        </div>
        <input
          className="busca busca-filtros"
          type="search"
          aria-label="Buscar aluno"
          placeholder="Buscar por nome ou telefone"
          value={busca}
          onChange={(e) => setBusca(e.target.value)}
        />
      </div>

      {mobile && alunos.data && alunos.data.length > 0 && (
        <ul className="cartoes">
          {filtrados.length === 0 && <li className="cartoes-vazio">Nenhum aluno nesta situação{busca ? ' com essa busca' : ''}.</li>}
          {filtrados.map((a) => (
            <li key={a.id}>
              <button className={a.ativo ? 'cartao' : 'cartao inativo'} onClick={() => setSelecionado(a)}>
                <span className="cartao-linha">
                  <span className="cartao-titulo">
                    {a.nome}
                    <Origem aluno={a} />
                  </span>
                  <span className="cartao-valor">{a.assinatura ? brl(a.assinatura.valor) : ''}</span>
                </span>
                <span className="cartao-linha">
                  <SituacaoAluno aluno={a} />
                  <span className="cartao-meta">{a.assinatura ? `${a.assinatura.plano}, dia ${a.assinatura.diaVencimento}` : ''}</span>
                </span>
                <span className="cartao-seta"><IconeSeta /></span>
              </button>
            </li>
          ))}
        </ul>
      )}

      {(!mobile || alunos.data?.length === 0) && (
      <section className="painel painel-tabela">
        {alunos.data?.length === 0 ? (
          <Vazio titulo="Nenhum aluno cadastrado">Cadastre um aluno e vincule a um plano para começar a cobrar.</Vazio>
        ) : (
          <table className="tabela">
            <thead>
              <tr>
                <th>Nome</th>
                <th>Telefone</th>
                <th>Situação</th>
                <th>Plano</th>
                <th className="num">Mensalidade</th>
                <th className="num">Vencimento</th>
                <th className="col-acoes"><span className="sr-only">Ações</span></th>
              </tr>
            </thead>
            <tbody>
              {filtrados.length === 0 && (
                <tr>
                  <td colSpan={7} className="tabela-vazia">
                    Nenhum aluno nesta situação{busca ? ' com essa busca' : ''}.
                  </td>
                </tr>
              )}
              {filtrados.map((a) => (
                <tr key={a.id} className={a.ativo ? '' : 'inativo'}>
                  <td>
                    {a.nome}
                    <Origem aluno={a} />
                  </td>
                  <td className="nowrap">{telefone(a.telefone)}</td>
                  <td>
                    <SituacaoAluno aluno={a} />
                  </td>
                  <td>{a.assinatura?.plano ?? ''}</td>
                  <td className="num">{a.assinatura ? brl(a.assinatura.valor) : ''}</td>
                  <td className="num">{a.assinatura ? `Dia ${a.assinatura.diaVencimento}` : ''}</td>
                  <td className="col-acoes">
                    {acoesDoAluno(a).map((ac) => (
                      <button key={ac.rotulo} className={ac.tom ? `acao acao-${ac.tom}` : 'acao'} onClick={ac.executar}>
                        {ac.rotulo.replace(' dados', '').replace(' aluno', '')}
                      </button>
                    ))}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        )}
      </section>
      )}

      <Modal titulo={selecionado?.nome ?? ''} aberto={selecionado !== null} onFechar={() => setSelecionado(null)}>
        {selecionado && (
          <>
            <dl className="folha-dados">
              <div>
                <dt>Situação</dt>
                <dd>
                  <SituacaoAluno aluno={selecionado} />
                </dd>
              </div>
              <div>
                <dt>Plano</dt>
                <dd>
                  {selecionado.assinatura
                    ? `${selecionado.assinatura.plano}, ${brl(selecionado.assinatura.valor)}, vence dia ${selecionado.assinatura.diaVencimento}`
                    : 'Sem plano'}
                </dd>
              </div>
              <div>
                <dt>WhatsApp</dt>
                <dd>{telefone(selecionado.telefone)}</dd>
              </div>
            </dl>
            <div className="folha-lista">
              {selecionado.emAtraso && selecionado.telefone && (
                <a
                  className="folha-item folha-item-forte"
                  target="_blank"
                  rel="noreferrer"
                  href={
                    linkWhatsAppAtraso({
                      telefone: selecionado.telefone,
                      aluno: selecionado.nome,
                      total: selecionado.emAtraso,
                      negocio: usuario?.nomeNegocio ?? '',
                    }) ?? undefined
                  }
                >
                  Cobrar {brl(selecionado.emAtraso)} no WhatsApp
                </a>
              )}
              {acoesDoAluno(selecionado).map((ac) => (
                <button
                  key={ac.rotulo}
                  className={ac.tom === 'discreta' ? 'folha-item folha-item-perigo' : ac.tom === 'forte' ? 'folha-item folha-item-forte' : 'folha-item'}
                  onClick={() => {
                    setSelecionado(null)
                    ac.executar()
                  }}
                >
                  {ac.rotulo}
                </button>
              ))}
            </div>
          </>
        )}
      </Modal>

      <Modal titulo={editando === 'novo' ? 'Novo aluno' : 'Editar aluno'} aberto={editando !== null} onFechar={() => setEditando(null)}>
        <form className="form" onSubmit={submitAluno}>
          <label>
            Nome completo
            <input required value={form.nome} onChange={(e) => setForm({ ...form, nome: e.target.value })} />
          </label>
          <div className="row">
            <label>
              WhatsApp (com DDD)
              <input
                inputMode="tel"
                placeholder="61 99999-9999"
                value={form.telefone}
                onChange={(e) => setForm({ ...form, telefone: e.target.value })}
              />
            </label>
            <label>
              CPF <span className="suave">(exigido pelo Asaas)</span>
              <input inputMode="numeric" value={form.cpf} onChange={(e) => setForm({ ...form, cpf: e.target.value })} />
            </label>
          </div>
          <label>
            E-mail
            <input type="email" value={form.email} onChange={(e) => setForm({ ...form, email: e.target.value })} />
          </label>
          <Erro erro={salvar.error} />
          <button className="btn btn-pri" disabled={salvar.isPending}>
            Salvar aluno
          </button>
        </form>
      </Modal>

      <Modal titulo={`Vincular plano: ${assinando?.nome ?? ''}`} aberto={assinando !== null} onFechar={() => setAssinando(null)}>
        {planosAtivos.length === 0 ? (
          <p className="suave">Crie um plano na tela Planos antes de vincular alunos.</p>
        ) : (
          <form className="form" onSubmit={submitAssinatura}>
            <label>
              Plano
              <select value={assinatura.planoId} onChange={(e) => setAssinatura({ ...assinatura, planoId: e.target.value })}>
                {planosAtivos.map((p) => (
                  <option key={p.id} value={p.id}>
                    {p.nome} — {brl(p.valor)}
                  </option>
                ))}
              </select>
            </label>
            <div className="row">
              <label>
                Dia do vencimento
                <input
                  type="number"
                  min={1}
                  max={28}
                  required
                  value={assinatura.diaVencimento}
                  onChange={(e) => setAssinatura({ ...assinatura, diaVencimento: Number(e.target.value) })}
                />
              </label>
              <label>
                Início
                <input
                  type="date"
                  required
                  value={assinatura.inicio}
                  onChange={(e) => setAssinatura({ ...assinatura, inicio: e.target.value })}
                />
              </label>
            </div>
            <label>
              Forma de pagamento
              <select
                value={assinatura.formaPagamento}
                onChange={(e) => setAssinatura({ ...assinatura, formaPagamento: e.target.value as FormaPagamento })}
              >
                <option value="INDEFINIDA">Aluno escolhe (Pix ou boleto)</option>
                <option value="PIX">Pix</option>
                <option value="BOLETO">Boleto</option>
              </select>
            </label>
            <Erro erro={assinar.error} />
            <button className="btn btn-pri" disabled={assinar.isPending}>
              Vincular ao plano
            </button>
          </form>
        )}
      </Modal>
    </>
  )
}

function SituacaoAluno({ aluno }: { aluno: Aluno }) {
  const s = situacao(aluno)
  if (s === 'emAtraso') return <span className="status status-vencida">{brl(aluno.emAtraso)} em atraso</span>
  if (s === 'emDia') return <span className="status status-paga">Em dia</span>
  if (s === 'semPlano') return <span className="status status-cancelada">Sem plano</span>
  return <span className="status status-cancelada">Inativo</span>
}

/** Selo "pelo link" nos 14 dias seguintes à matrícula feita pelo próprio aluno. */
function Origem({ aluno }: { aluno: Aluno }) {
  if (aluno.origem !== 'LINK') return null
  const dias = (Date.now() - new Date(aluno.criadoEm).getTime()) / 86_400_000
  return dias <= 14 ? <span className="etiqueta etiqueta-nova">Novo pelo link</span> : null
}
