import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useState, type FormEvent } from 'react'
import { Cabecalho, Erro } from '../components/ui'
import { api } from '../lib/api'
import type { AsaasAmbiente, Configuracao } from '../types'

function Copiavel({ valor }: { valor: string }) {
  const [copiado, setCopiado] = useState(false)
  return (
    <div className="copiavel">
      <code>{valor}</code>
      <button
        type="button"
        className="btn btn-sec btn-p"
        onClick={() => {
          navigator.clipboard?.writeText(valor).then(() => {
            setCopiado(true)
            setTimeout(() => setCopiado(false), 1500)
          })
        }}
      >
        {copiado ? 'Copiado!' : 'Copiar'}
      </button>
    </div>
  )
}

export function Configuracoes() {
  const qc = useQueryClient()
  const config = useQuery({ queryKey: ['configuracao'], queryFn: () => api<Configuracao>('/configuracao') })
  const [apiKey, setApiKey] = useState('')
  const [ambiente, setAmbiente] = useState<AsaasAmbiente>('SANDBOX')

  const atualizar = (c: Configuracao) => qc.setQueryData(['configuracao'], c)

  const salvarAsaas = useMutation({
    mutationFn: () => api<Configuracao>('/configuracao/asaas', { method: 'PUT', body: { apiKey, ambiente } }),
    onSuccess: (c) => {
      atualizar(c)
      setApiKey('')
    },
  })

  const removerAsaas = useMutation({
    mutationFn: () => api<Configuracao>('/configuracao/asaas', { method: 'DELETE' }),
    onSuccess: atualizar,
  })

  function submit(e: FormEvent) {
    e.preventDefault()
    salvarAsaas.mutate()
  }

  const c = config.data

  return (
    <>
      <Cabecalho titulo="Configurações" descricao={c?.nomeNegocio} />
      <Erro erro={config.error} />

      <section className="painel painel-form">
        <header className="painel-topo">
          <h2>Integração com o Asaas</h2>
          {c && (
            <span className={`status ${c.asaasConfigurado ? 'status-paga' : 'status-pendente'}`}>
              {c.asaasConfigurado ? `Conectado ao ${c.asaasAmbiente === 'PRODUCAO' ? 'ambiente de produção' : 'sandbox'}` : 'Não conectado'}
            </span>
          )}
        </header>
        <p className="suave">
          O dinheiro cai direto na <strong>sua</strong> conta Asaas — o Mensalli nunca toca nele. A chave de API fica
          guardada criptografada.
        </p>

        <form className="form" onSubmit={submit}>
          <div className="row">
            <label>
              Chave de API {c?.asaasConfigurado && <span className="suave">(cole uma nova para trocar)</span>}
              <input
                type="password"
                required
                autoComplete="off"
                placeholder="$aact_..."
                value={apiKey}
                onChange={(e) => setApiKey(e.target.value)}
              />
            </label>
            <label>
              Ambiente
              <select value={ambiente} onChange={(e) => setAmbiente(e.target.value as AsaasAmbiente)}>
                <option value="SANDBOX">Sandbox (testes)</option>
                <option value="PRODUCAO">Produção</option>
              </select>
            </label>
          </div>
          <Erro erro={salvarAsaas.error ?? removerAsaas.error} />
          <div className="form-actions">
            <button className="btn btn-pri" disabled={salvarAsaas.isPending}>
              {salvarAsaas.isPending ? 'Validando…' : 'Validar e salvar'}
            </button>
            {c?.asaasConfigurado && (
              <button
                type="button"
                className="btn btn-discreto"
                onClick={() => window.confirm('Desconectar o Asaas? As cobranças voltam ao modo manual.') && removerAsaas.mutate()}
              >
                Desconectar
              </button>
            )}
          </div>
        </form>
      </section>

      {c && (
        <section className="painel painel-form">
          <header className="painel-topo"><h2>Baixa automática de pagamentos</h2></header>
          <p className="suave">
            No painel do Asaas, vá em <em>Integrações → Webhooks</em>, crie um webhook de <strong>cobranças</strong> com a
            URL e o token abaixo. É assim que o Mensalli fica sabendo, na hora, que um aluno pagou.
          </p>
          <label className="rotulo-fixo">URL do webhook</label>
          <Copiavel valor={c.webhookUrl} />
          <label className="rotulo-fixo">Token de autenticação</label>
          <Copiavel valor={c.webhookToken} />
        </section>
      )}
    </>
  )
}
