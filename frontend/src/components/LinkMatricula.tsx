import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useState } from 'react'
import { useAuth } from '../auth/AuthContext'
import { api } from '../lib/api'
import type { LinkMatricula as Link } from '../types'
import { Erro, Modal } from './ui'

/** Janela para ligar, copiar e compartilhar o link público de matrícula. */
export function LinkMatricula({ aberto, onFechar }: { aberto: boolean; onFechar: () => void }) {
  const qc = useQueryClient()
  const { usuario } = useAuth()
  const link = useQuery({ queryKey: ['matricula'], queryFn: () => api<Link>('/matricula'), enabled: aberto })
  const [copiado, setCopiado] = useState(false)

  const atualizar = (l: Link) => qc.setQueryData(['matricula'], l)
  const ativar = useMutation({
    mutationFn: (ativo: boolean) => api<Link>('/matricula', { method: 'PUT', body: { ativo } }),
    onSuccess: atualizar,
  })
  const novo = useMutation({
    mutationFn: () => api<Link>('/matricula/novo-link', { method: 'POST' }),
    onSuccess: atualizar,
  })

  const l = link.data
  const url = l ? `${window.location.origin}/matricula/${l.slug}` : ''
  const mensagem = `Faça sua matrícula na ${usuario?.nomeNegocio ?? ''} por aqui: ${url}`

  return (
    <Modal titulo="Link de matrícula" aberto={aberto} onFechar={onFechar}>
      <p className="suave modal-texto">
        Mande este link para novos alunos. Eles escolhem o plano, preenchem os dados e já recebem a primeira cobrança, sem você
        digitar nada.
      </p>
      <Erro erro={link.error ?? ativar.error ?? novo.error} />
      {l && (
        <>
          <label className="linha-chave">
            <span>
              <strong>{l.ativo ? 'Link ativo' : 'Link desativado'}</strong>
              <small className="suave">{l.ativo ? 'Qualquer pessoa com o link pode se matricular' : 'Quem abrir o link vê uma mensagem de indisponível'}</small>
            </span>
            <button
              type="button"
              role="switch"
              aria-checked={l.ativo}
              aria-label="Ativar link de matrícula"
              className="chave"
              disabled={ativar.isPending}
              onClick={() => ativar.mutate(!l.ativo)}
            >
              <span />
            </button>
          </label>

          <div className="copiavel">
            <code>{url}</code>
            <button
              type="button"
              className="btn btn-sec btn-p"
              onClick={() =>
                navigator.clipboard?.writeText(url).then(() => {
                  setCopiado(true)
                  setTimeout(() => setCopiado(false), 1500)
                })
              }
            >
              {copiado ? 'Copiado!' : 'Copiar'}
            </button>
          </div>

          <div className="folha-lista link-acoes">
            <a
              className={l.ativo ? 'folha-item folha-item-forte' : 'folha-item folha-item-forte desabilitado'}
              href={`https://wa.me/?text=${encodeURIComponent(mensagem)}`}
              target="_blank"
              rel="noreferrer"
              aria-disabled={!l.ativo}
            >
              Enviar pelo WhatsApp
            </a>
            <a className="folha-item" href={url} target="_blank" rel="noreferrer">
              Abrir a página de matrícula
            </a>
            <button
              className="folha-item folha-item-perigo"
              onClick={() =>
                window.confirm('Gerar um link novo? O link atual para de funcionar para quem ainda não se matriculou.') && novo.mutate()
              }
            >
              Gerar link novo
            </button>
          </div>
        </>
      )}
    </Modal>
  )
}
