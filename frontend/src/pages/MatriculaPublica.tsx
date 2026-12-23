import { useMutation, useQuery } from '@tanstack/react-query'
import { useState, type FormEvent } from 'react'
import { useParams } from 'react-router-dom'
import { Erro, Logo } from '../components/ui'
import { api } from '../lib/api'
import { brl, data, periodicidade } from '../lib/format'
import type { MatriculaConcluida, PaginaMatricula } from '../types'

/** Página pública: o aluno se matricula sozinho pelo link que o negócio compartilhou. */
export function MatriculaPublica() {
  const { slug } = useParams()
  const pagina = useQuery({
    queryKey: ['publico', 'matricula', slug],
    queryFn: () => api<PaginaMatricula>(`/publico/matricula/${slug}`),
    retry: false,
  })

  const [form, setForm] = useState({ nome: '', cpf: '', email: '', telefone: '', site: '' })
  const [planoId, setPlanoId] = useState<string | null>(null)
  const [dia, setDia] = useState<number | null>(null)
  const [aceite, setAceite] = useState(false)

  const enviar = useMutation({
    mutationFn: () =>
      api<MatriculaConcluida>(`/publico/matricula/${slug}`, {
        method: 'POST',
        body: { ...form, planoId, diaVencimento: dia, aceite },
      }),
  })

  const p = pagina.data
  const plano = p?.planos.find((x) => x.id === planoId)

  function submit(e: FormEvent) {
    e.preventDefault()
    enviar.mutate()
  }

  const set = (k: keyof typeof form) => (e: React.ChangeEvent<HTMLInputElement>) => setForm({ ...form, [k]: e.target.value })

  return (
    <div className="publico">
      <header className="publico-topo">
        <div className="publico-topo-inner">
          <span className="publico-negocio">{p?.negocio ?? 'Matrícula'}</span>
        </div>
      </header>

      <main className="publico-corpo">
        {pagina.isLoading && <p className="suave">Carregando…</p>}

        {pagina.isError && (
          <div className="publico-cartao publico-msg">
            <h1>Link indisponível</h1>
            <p>Este link de matrícula não está ativo. Peça um link novo para quem te enviou.</p>
          </div>
        )}

        {enviar.data ? (
          <Concluida r={enviar.data} />
        ) : (
          p && (
            <form className="publico-cartao form" onSubmit={submit} noValidate>
              <div>
                <h1>Faça sua matrícula</h1>
                <p className="suave">Leva um minuto. Depois é só pagar a primeira mensalidade.</p>
              </div>

              {p.planos.length === 0 ? (
                <p className="aviso aviso-alerta aviso-bloco">Nenhum plano disponível no momento. Fale com {p.negocio}.</p>
              ) : (
                <fieldset className="publico-grupo">
                  <legend>Escolha seu plano</legend>
                  <div className="opcoes-plano">
                    {p.planos.map((pl) => (
                      <label key={pl.id} className={planoId === pl.id ? 'opcao-plano marcada' : 'opcao-plano'}>
                        <input type="radio" name="plano" value={pl.id} checked={planoId === pl.id} onChange={() => setPlanoId(pl.id)} />
                        <span className="opcao-plano-nome">{pl.nome}</span>
                        <span className="opcao-plano-valor">
                          {brl(pl.valor)}
                          <small>{periodicidade(pl.periodicidadeMeses).toLowerCase()}</small>
                        </span>
                      </label>
                    ))}
                  </div>
                </fieldset>
              )}

              <fieldset className="publico-grupo">
                <legend>Seus dados</legend>
                <label>
                  Nome completo
                  <input required autoComplete="name" value={form.nome} onChange={set('nome')} />
                </label>
                <div className="row">
                  <label>
                    CPF
                    <input required inputMode="numeric" autoComplete="off" placeholder="000.000.000-00" value={form.cpf} onChange={set('cpf')} />
                  </label>
                  <label>
                    WhatsApp
                    <input required inputMode="tel" autoComplete="tel" placeholder="(61) 99999-9999" value={form.telefone} onChange={set('telefone')} />
                  </label>
                </div>
                <label>
                  E-mail <span className="suave">(para receber os lembretes e recibos)</span>
                  <input required type="email" autoComplete="email" value={form.email} onChange={set('email')} />
                </label>
                {/* Campo invisível para pessoas; robôs costumam preencher */}
                <input className="pote" tabIndex={-1} autoComplete="off" aria-hidden="true" value={form.site} onChange={set('site')} />
              </fieldset>

              <fieldset className="publico-grupo">
                <legend>Melhor dia para pagar</legend>
                <div className="opcoes-dia">
                  {p.diasVencimento.map((d) => (
                    <label key={d} className={dia === d ? 'opcao-dia marcada' : 'opcao-dia'}>
                      <input type="radio" name="dia" value={d} checked={dia === d} onChange={() => setDia(d)} />
                      Dia {d}
                    </label>
                  ))}
                </div>
              </fieldset>

              <label className="check publico-aceite">
                <input type="checkbox" checked={aceite} onChange={(e) => setAceite(e.target.checked)} />
                <span>
                  Autorizo {p.negocio} a usar meus dados para cadastro e cobrança das mensalidades, com envio de lembretes
                  por e-mail e WhatsApp.
                </span>
              </label>

              <Erro erro={enviar.error} />

              <button className="btn btn-pri btn-largo" disabled={enviar.isPending || !planoId || !dia || !aceite}>
                {enviar.isPending
                  ? 'Enviando…'
                  : plano
                    ? `Confirmar matrícula, ${brl(plano.valor)}`
                    : 'Confirmar matrícula'}
              </button>
              {(!planoId || !dia || !aceite) && (
                <p className="publico-falta suave">
                  {!planoId ? 'Escolha um plano' : !dia ? 'Escolha o dia de pagamento' : 'Marque a autorização acima'} para
                  continuar.
                </p>
              )}
            </form>
          )
        )}
      </main>

      <footer className="publico-rodape">
        Matrícula e cobrança por <Logo />
      </footer>
    </div>
  )
}

function Concluida({ r }: { r: MatriculaConcluida }) {
  const primeiroNome = r.aluno.split(' ')[0]
  const c = r.primeiraCobranca
  return (
    <div className="publico-cartao publico-msg">
      <span className="publico-ok" aria-hidden="true">
        <svg viewBox="0 0 24 24" width="28" height="28" fill="none" stroke="currentColor" strokeWidth="2.4" strokeLinecap="round" strokeLinejoin="round">
          <path d="M5 12.5l4.5 4.5L19 7.5" />
        </svg>
      </span>
      <h1>Matrícula feita, {primeiroNome}!</h1>
      <p>
        Você está no plano <strong>{r.plano}</strong> de {r.negocio}, com mensalidade de {brl(r.valor)}.
      </p>
      {c?.linkPagamento ? (
        <>
          <p>
            Sua primeira mensalidade vence em <strong>{data(c.vencimento)}</strong>.
          </p>
          <a className="btn btn-pri btn-largo" href={c.linkPagamento}>
            Pagar com Pix ou boleto
          </a>
        </>
      ) : (
        <p>
          A primeira mensalidade vence em <strong>{data(r.primeiroVencimento)}</strong>. Você vai receber o link de pagamento
          por e-mail alguns dias antes.
        </p>
      )}
    </div>
  )
}
