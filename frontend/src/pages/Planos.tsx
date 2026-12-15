import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useState, type FormEvent } from 'react'
import { Cabecalho, Erro, Modal, Vazio } from '../components/ui'
import { api } from '../lib/api'
import { brl, periodicidade } from '../lib/format'
import type { Plano } from '../types'

type Form = { nome: string; valor: string; periodicidadeMeses: number; ativo: boolean }
const VAZIO: Form = { nome: '', valor: '', periodicidadeMeses: 1, ativo: true }

export function Planos() {
  const qc = useQueryClient()
  const planos = useQuery({ queryKey: ['planos'], queryFn: () => api<Plano[]>('/planos') })
  const [editando, setEditando] = useState<Plano | 'novo' | null>(null)
  const [form, setForm] = useState<Form>(VAZIO)

  const salvar = useMutation({
    mutationFn: () => {
      const body = { ...form, valor: Number(form.valor.replace(',', '.')) }
      return editando && editando !== 'novo'
        ? api<Plano>(`/planos/${editando.id}`, { method: 'PUT', body })
        : api<Plano>('/planos', { method: 'POST', body })
    },
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: ['planos'] })
      setEditando(null)
    },
  })

  function abrir(p: Plano | 'novo') {
    salvar.reset()
    setEditando(p)
    setForm(
      p === 'novo'
        ? VAZIO
        : { nome: p.nome, valor: String(p.valor).replace('.', ','), periodicidadeMeses: p.periodicidadeMeses, ativo: p.ativo },
    )
  }

  function submit(e: FormEvent) {
    e.preventDefault()
    salvar.mutate()
  }

  return (
    <>
      <Cabecalho
        titulo="Planos"
        descricao="Valores e frequência de cobrança oferecidos aos alunos"
        acoes={
          <button className="btn btn-pri" onClick={() => abrir('novo')}>
            Criar plano
          </button>
        }
      />
      <Erro erro={planos.error} />

      <section className="painel painel-tabela">
        {planos.data?.length === 0 ? (
          <Vazio titulo="Nenhum plano criado">
            Crie o que você cobra dos alunos, por exemplo “Musculação 3x por semana”, R$ 150,00 por mês.
          </Vazio>
        ) : (
          <table className="tabela">
            <thead>
              <tr>
                <th>Plano</th>
                <th>Cobrança</th>
                <th className="num">Valor</th>
                <th className="col-acoes">
                  <span className="sr-only">Ações</span>
                </th>
              </tr>
            </thead>
            <tbody>
              {planos.data?.map((p) => (
                <tr key={p.id} className={p.ativo ? '' : 'inativo'}>
                  <td>
                    {p.nome}
                    {!p.ativo && <span className="etiqueta">Desativado</span>}
                  </td>
                  <td>{periodicidade(p.periodicidadeMeses)}</td>
                  <td className="num forte">{brl(p.valor)}</td>
                  <td className="col-acoes">
                    <button className="acao" onClick={() => abrir(p)}>
                      Editar
                    </button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        )}
      </section>

      <Modal titulo={editando === 'novo' ? 'Novo plano' : 'Editar plano'} aberto={editando !== null} onFechar={() => setEditando(null)}>
        <form className="form" onSubmit={submit}>
          <label>
            Nome
            <input required value={form.nome} onChange={(e) => setForm({ ...form, nome: e.target.value })} />
          </label>
          <div className="row">
            <label>
              Valor (R$)
              <input
                required
                inputMode="decimal"
                placeholder="150,00"
                value={form.valor}
                onChange={(e) => setForm({ ...form, valor: e.target.value })}
              />
            </label>
            <label>
              Cobrança
              <select
                value={form.periodicidadeMeses}
                onChange={(e) => setForm({ ...form, periodicidadeMeses: Number(e.target.value) })}
              >
                {[1, 3, 6, 12].map((m) => (
                  <option key={m} value={m}>
                    {periodicidade(m)}
                  </option>
                ))}
              </select>
            </label>
          </div>
          {editando !== 'novo' && (
            <label className="check">
              <input type="checkbox" checked={form.ativo} onChange={(e) => setForm({ ...form, ativo: e.target.checked })} />
              Disponível para novos alunos
            </label>
          )}
          <Erro erro={salvar.error} />
          <button className="btn btn-pri" disabled={salvar.isPending}>
            Salvar plano
          </button>
        </form>
      </Modal>
    </>
  )
}
