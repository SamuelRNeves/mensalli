import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useMemo, useRef, useState } from 'react'
import { Link } from 'react-router-dom'
import { Cabecalho, Erro } from '../components/ui'
import { api } from '../lib/api'
import { CAMPOS, MODELO_CSV, detectarColunas, lerArquivo, montarLinhas, semAcento, type Campo, type Mapeamento } from '../lib/planilha'
import type { Plano, ResultadoImportacao } from '../types'

const LIMITE = 1000

function baixarModelo() {
  // BOM para o Excel abrir com acentos certos
  const blob = new Blob(['\uFEFF' + MODELO_CSV], { type: 'text/csv;charset=utf-8' })
  const url = URL.createObjectURL(blob)
  const a = document.createElement('a')
  a.href = url
  a.download = 'modelo-alunos-mensalli.csv'
  a.click()
  URL.revokeObjectURL(url)
}

export function ImportarAlunos() {
  const qc = useQueryClient()
  const planos = useQuery({ queryKey: ['planos'], queryFn: () => api<Plano[]>('/planos') })
  const entrada = useRef<HTMLInputElement>(null)

  const [arquivo, setArquivo] = useState<string | null>(null)
  const [dados, setDados] = useState<string[][] | null>(null)
  const [mapa, setMapa] = useState<Mapeamento | null>(null)
  const [erroLeitura, setErroLeitura] = useState<string | null>(null)
  const [arrastando, setArrastando] = useState(false)
  const [vincular, setVincular] = useState(true)

  const linhas = useMemo(() => (dados && mapa ? montarLinhas(dados, mapa) : []), [dados, mapa])

  // Planos citados na planilha que não existem no Mensalli (avisa antes de importar)
  const planosDesconhecidos = useMemo(() => {
    const existentes = new Set((planos.data ?? []).filter((p) => p.ativo).map((p) => semAcento(p.nome).replace(/\s+/g, ' ')))
    const faltando = new Set<string>()
    for (const l of linhas) if (l.plano && !existentes.has(semAcento(l.plano).replace(/\s+/g, ' '))) faltando.add(l.plano)
    return [...faltando]
  }, [linhas, planos.data])

  const importar = useMutation({
    mutationFn: () => api<ResultadoImportacao>('/alunos/importar', { method: 'POST', body: { linhas, vincularPlanos: vincular } }),
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: ['alunos'] })
      qc.invalidateQueries({ queryKey: ['dashboard'] })
    },
  })

  async function abrir(f: File | undefined) {
    if (!f) return
    setErroLeitura(null)
    importar.reset()
    try {
      const lido = await lerArquivo(f)
      if (lido.length < 2) throw new Error('A planilha está vazia ou só tem o cabeçalho.')
      setArquivo(f.name)
      setDados(lido)
      setMapa(detectarColunas(lido[0]))
    } catch (e) {
      setErroLeitura(e instanceof Error ? e.message : 'Não consegui ler este arquivo.')
    }
  }

  function recomecar() {
    setArquivo(null)
    setDados(null)
    setMapa(null)
    importar.reset()
    if (entrada.current) entrada.current.value = ''
  }

  const r = importar.data
  const cabecalho = dados?.[0] ?? []
  const semNome = mapa?.nome === null
  const temPlanoNaPlanilha = mapa?.plano !== null && mapa?.plano !== undefined

  return (
    <>
      <Cabecalho
        titulo="Importar alunos"
        descricao="Traga sua lista de alunos de uma planilha do Excel ou Google Planilhas"
        acoes={
          <Link to="/alunos" className="btn btn-sec">
            Voltar para alunos
          </Link>
        }
      />

      {/* Passo 3: resultado */}
      {r ? (
        <section className="painel">
          <header className="painel-topo">
            <h2>Importação concluída</h2>
          </header>
          <dl className="resultado-numeros">
            <div>
              <dt>Alunos importados</dt>
              <dd>{r.importados}</dd>
            </div>
            <div>
              <dt>Vinculados a um plano</dt>
              <dd>{r.comPlano}</dd>
            </div>
            <div>
              <dt>Já cadastrados</dt>
              <dd>{r.ignorados.length}</dd>
            </div>
            <div>
              <dt>Com erro</dt>
              <dd className={r.erros.length ? 'valor-atraso' : ''}>{r.erros.length}</dd>
            </div>
          </dl>
          {r.comPlano > 0 && (
            <div className="painel-texto">
              <p>
                As cobranças de quem foi vinculado a um plano saem na rotina diária, alguns dias antes de cada vencimento. Para
                gerar agora, use <strong>Cobranças → Gerar cobranças agora</strong>.
              </p>
            </div>
          )}
          <Ocorrencias titulo="Não importados (corrija na planilha e importe de novo)" itens={r.erros} classe="valor-atraso" />
          <Ocorrencias titulo="Importados com ressalva" itens={r.avisos} />
          <Ocorrencias titulo="Pulados por já estarem cadastrados" itens={r.ignorados} />
          <footer className="painel-rodape">
            <button className="btn btn-sec" onClick={recomecar}>
              Importar outra planilha
            </button>
            <Link to="/alunos" className="btn btn-pri">
              Ver alunos
            </Link>
          </footer>
        </section>
      ) : !dados ? (
        /* Passo 1: escolher arquivo */
        <section className="painel">
          <div
            className={arrastando ? 'soltar ativo' : 'soltar'}
            onDragOver={(e) => {
              e.preventDefault()
              setArrastando(true)
            }}
            onDragLeave={() => setArrastando(false)}
            onDrop={(e) => {
              e.preventDefault()
              setArrastando(false)
              abrir(e.dataTransfer.files[0])
            }}
          >
            <strong>Arraste a planilha para cá</strong>
            <span className="suave">Arquivos .xlsx (Excel) ou .csv, com uma linha de cabeçalho e um aluno por linha</span>
            <button className="btn btn-pri" onClick={() => entrada.current?.click()}>
              Escolher arquivo
            </button>
            <input
              ref={entrada}
              type="file"
              accept=".xlsx,.csv,.txt,text/csv,application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
              hidden
              onChange={(e) => abrir(e.target.files?.[0])}
            />
          </div>
          {erroLeitura && <p className="aviso aviso-erro painel-aviso">{erroLeitura}</p>}
          <div className="painel-texto">
            <p>
              Só o <strong>nome</strong> é obrigatório. Também dá para trazer WhatsApp, CPF, e-mail, o nome do plano e o dia de
              vencimento. Alunos que já existem no Mensalli são pulados.
            </p>
            <button className="acao" onClick={baixarModelo}>
              Baixar planilha modelo
            </button>
          </div>
        </section>
      ) : (
        /* Passo 2: conferir colunas */
        <section className="painel">
          <header className="painel-topo">
            <h2>Confira as colunas</h2>
            <span className="suave">
              {arquivo}, {linhas.length} {linhas.length === 1 ? 'aluno' : 'alunos'}
            </span>
          </header>
          <div className="painel-texto">
            <p>Identifiquei as colunas pelo cabeçalho. Ajuste se alguma estiver errada.</p>
          </div>
          <div className="mapa-colunas">
            {CAMPOS.map(({ campo, rotulo, obrigatorio }) => (
              <label key={campo}>
                <span>
                  {rotulo}
                  {obrigatorio && <span className="suave"> (obrigatório)</span>}
                </span>
                <select
                  value={mapa![campo] ?? ''}
                  onChange={(e) => setMapa({ ...mapa!, [campo]: e.target.value === '' ? null : Number(e.target.value) } as Mapeamento)}
                >
                  <option value="">Não importar</option>
                  {cabecalho.map((c, i) => (
                    <option key={i} value={i}>
                      {c || `Coluna ${i + 1}`}
                    </option>
                  ))}
                </select>
              </label>
            ))}
          </div>

          <div className="painel-tabela previa-tabela">
            <table className="tabela">
              <thead>
                <tr>
                  <th>Linha</th>
                  {CAMPOS.filter(({ campo }) => mapa![campo] !== null).map(({ campo, rotulo }) => (
                    <th key={campo}>{rotulo}</th>
                  ))}
                </tr>
              </thead>
              <tbody>
                {linhas.slice(0, 5).map((l) => (
                  <tr key={l.linha}>
                    <td className="suave">{l.linha}</td>
                    {CAMPOS.filter(({ campo }) => mapa![campo] !== null).map(({ campo }) => (
                      <td key={campo}>{valorDe(l, campo)}</td>
                    ))}
                  </tr>
                ))}
              </tbody>
            </table>
            {linhas.length > 5 && <p className="suave previa-mais">
                e mais {linhas.length - 5} {linhas.length - 5 === 1 ? 'linha' : 'linhas'}
              </p>}
          </div>

          {temPlanoNaPlanilha && (
            <div className="painel-texto">
              <label className="check-linha">
                <input type="checkbox" checked={vincular} onChange={(e) => setVincular(e.target.checked)} />
                Vincular cada aluno ao plano informado na planilha
              </label>
              {vincular && planosDesconhecidos.length > 0 && (
                <p className="aviso aviso-alerta aviso-bloco">
                  Estes planos não existem no Mensalli e os alunos deles entram sem plano:{' '}
                  <strong>{planosDesconhecidos.slice(0, 6).join(', ')}</strong>
                  {planosDesconhecidos.length > 6 ? ` e mais ${planosDesconhecidos.length - 6}` : ''}.{' '}
                  <Link to="/planos">Criar planos</Link>
                </p>
              )}
            </div>
          )}

          {semNome && <p className="aviso aviso-erro painel-aviso">Escolha qual coluna tem o nome dos alunos.</p>}
          {linhas.length > LIMITE && (
            <p className="aviso aviso-erro painel-aviso">
              A planilha tem {linhas.length} alunos. Importe no máximo {LIMITE} por vez, dividindo o arquivo.
            </p>
          )}
          <Erro erro={importar.error} />

          <footer className="painel-rodape">
            <button className="btn btn-sec" onClick={recomecar}>
              Escolher outro arquivo
            </button>
            <button
              className="btn btn-pri"
              disabled={semNome || linhas.length === 0 || linhas.length > LIMITE || importar.isPending}
              onClick={() => importar.mutate()}
            >
              {importar.isPending ? 'Importando…' : `Importar ${linhas.length} ${linhas.length === 1 ? 'aluno' : 'alunos'}`}
            </button>
          </footer>
        </section>
      )}
    </>
  )
}

function valorDe(l: ReturnType<typeof montarLinhas>[number], campo: Campo) {
  return campo === 'dia' ? l.diaVencimento : l[campo]
}

function Ocorrencias({ titulo, itens, classe }: { titulo: string; itens: { linha: number; nome: string; motivo: string }[]; classe?: string }) {
  if (itens.length === 0) return null
  return (
    <details className="ocorrencias" open={itens.length <= 10}>
      <summary>
        {titulo} ({itens.length})
      </summary>
      <ul>
        {itens.map((o) => (
          <li key={`${o.linha}-${o.motivo}`}>
            <span className="suave">Linha {o.linha}</span>
            <span>{o.nome || 'sem nome'}</span>
            <span className={classe}>{o.motivo}</span>
          </li>
        ))}
      </ul>
    </details>
  )
}
