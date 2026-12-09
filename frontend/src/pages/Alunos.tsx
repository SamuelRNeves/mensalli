import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useMemo, useState, type FormEvent } from 'react'
import { Erro, Modal, PageHeader, Vazio } from '../components/ui'
import { api } from '../lib/api'
import { brl, telefone } from '../lib/format'
import type { Aluno, FormaPagamento, Plano } from '../types'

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
  const [editando, setEditando] = useState<Aluno | 'novo' | null>(null)
  const [form, setForm] = useState<FormAluno>(VAZIO)
  const [assinando, setAssinando] = useState<Aluno | null>(null)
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

  const filtrados = useMemo(() => {
    const q = busca.trim().toLowerCase()
    return (alunos.data ?? []).filter((a) => !q || a.nome.toLowerCase().includes(q) || a.telefone?.includes(q))
  }, [alunos.data, busca])

  const planosAtivos = (planos.data ?? []).filter((p) => p.ativo)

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
      <PageHeader
        titulo="Alunos"
        subtitulo={alunos.data ? `${alunos.data.filter((a) => a.ativo).length} ativos` : undefined}
        acoes={
          <button className="btn btn-primary" onClick={() => abrirForm('novo')}>
            + Novo aluno
          </button>
        }
      />
      <Erro erro={alunos.error ?? acao.error} />

      <input
        className="busca"
        placeholder="Buscar por nome ou telefone…"
        value={busca}
        onChange={(e) => setBusca(e.target.value)}
      />

      <section className="card">
        {alunos.data?.length === 0 ? (
          <Vazio>Cadastre seu primeiro aluno e vincule a um plano para começar a cobrar.</Vazio>
        ) : (
          <table className="table">
            <thead>
              <tr>
                <th>Nome</th>
                <th>Telefone</th>
                <th>Plano</th>
                <th>Vence dia</th>
                <th className="acoes">Ações</th>
              </tr>
            </thead>
            <tbody>
              {filtrados.map((a) => (
                <tr key={a.id} className={a.ativo ? '' : 'inativo'}>
                  <td>
                    {a.nome}
                    {!a.ativo && <span className="muted small"> (inativo)</span>}
                  </td>
                  <td>{telefone(a.telefone)}</td>
                  <td>{a.assinatura ? `${a.assinatura.plano} · ${brl(a.assinatura.valor)}` : <span className="muted">—</span>}</td>
                  <td>{a.assinatura?.diaVencimento ?? '—'}</td>
                  <td className="acoes">
                    <button className="btn btn-sm" onClick={() => abrirForm(a)}>
                      Editar
                    </button>
                    {a.ativo && !a.assinatura && (
                      <button className="btn btn-sm btn-primary" onClick={() => abrirAssinatura(a)}>
                        Assinar plano
                      </button>
                    )}
                    {a.assinatura && (
                      <button
                        className="btn btn-sm btn-ghost"
                        onClick={() =>
                          window.confirm(`Cancelar a assinatura de ${a.nome}? Novas cobranças deixam de ser geradas.`) &&
                          acao.mutate(`/assinaturas/${a.assinatura!.id}/cancelar`)
                        }
                      >
                        Cancelar plano
                      </button>
                    )}
                    {a.ativo && !a.assinatura && (
                      <button className="btn btn-sm btn-ghost" onClick={() => acao.mutate(`/alunos/${a.id}/desativar`)}>
                        Desativar
                      </button>
                    )}
                    {!a.ativo && (
                      <button className="btn btn-sm" onClick={() => acao.mutate(`/alunos/${a.id}/reativar`)}>
                        Reativar
                      </button>
                    )}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        )}
      </section>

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
              CPF <span className="muted">(exigido pelo Asaas)</span>
              <input inputMode="numeric" value={form.cpf} onChange={(e) => setForm({ ...form, cpf: e.target.value })} />
            </label>
          </div>
          <label>
            E-mail
            <input type="email" value={form.email} onChange={(e) => setForm({ ...form, email: e.target.value })} />
          </label>
          <Erro erro={salvar.error} />
          <button className="btn btn-primary" disabled={salvar.isPending}>
            Salvar
          </button>
        </form>
      </Modal>

      <Modal titulo={`Assinar plano — ${assinando?.nome ?? ''}`} aberto={assinando !== null} onFechar={() => setAssinando(null)}>
        {planosAtivos.length === 0 ? (
          <p className="muted">Crie um plano primeiro na tela Planos.</p>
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
            <button className="btn btn-primary" disabled={assinar.isPending}>
              Confirmar assinatura
            </button>
          </form>
        )}
      </Modal>
    </>
  )
}
