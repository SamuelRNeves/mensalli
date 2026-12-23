/**
 * Leitura de planilhas de alunos no navegador (CSV ou Excel), sem enviar o arquivo ao servidor.
 * Só as linhas já separadas vão para a API.
 */

export type Campo = 'nome' | 'cpf' | 'email' | 'telefone' | 'plano' | 'dia'

export const CAMPOS: { campo: Campo; rotulo: string; obrigatorio?: boolean }[] = [
  { campo: 'nome', rotulo: 'Nome', obrigatorio: true },
  { campo: 'telefone', rotulo: 'WhatsApp' },
  { campo: 'cpf', rotulo: 'CPF' },
  { campo: 'email', rotulo: 'E-mail' },
  { campo: 'plano', rotulo: 'Plano' },
  { campo: 'dia', rotulo: 'Dia de vencimento' },
]

/** Nomes de coluna que as pessoas costumam usar para cada campo (já sem acento e em minúsculas). */
const SINONIMOS: Record<Campo, string[]> = {
  nome: ['nome', 'nome completo', 'aluno', 'aluna', 'cliente', 'nome do aluno'],
  cpf: ['cpf', 'documento', 'cpf/cnpj', 'cpf cnpj', 'doc'],
  email: ['email', 'e-mail', 'e mail', 'mail', 'correio'],
  telefone: ['telefone', 'celular', 'whatsapp', 'whats', 'zap', 'fone', 'contato', 'tel'],
  plano: ['plano', 'modalidade', 'pacote', 'turma', 'servico'],
  dia: ['dia', 'vencimento', 'dia de vencimento', 'dia vencimento', 'dia_vencimento', 'venc', 'dia pagamento'],
}

export function semAcento(s: string) {
  return s.normalize('NFD').replace(/\p{M}/gu, '').trim().toLowerCase()
}

export type Mapeamento = Record<Campo, number | null>

/** Descobre qual coluna é qual pelo cabeçalho. */
export function detectarColunas(cabecalho: string[]): Mapeamento {
  const normal = cabecalho.map((c) => semAcento(c).replace(/[_.]/g, ' ').replace(/\s+/g, ' '))
  const mapa = {} as Mapeamento
  const usadas = new Set<number>()
  for (const { campo } of CAMPOS) {
    let idx = normal.findIndex((c, i) => !usadas.has(i) && SINONIMOS[campo].includes(c))
    if (idx === -1) idx = normal.findIndex((c, i) => !usadas.has(i) && SINONIMOS[campo].some((s) => c.startsWith(s)))
    mapa[campo] = idx === -1 ? null : idx
    if (idx !== -1) usadas.add(idx)
  }
  return mapa
}

function celulaParaTexto(v: unknown): string {
  if (v === null || v === undefined) return ''
  if (v instanceof Date) {
    return `${String(v.getUTCDate()).padStart(2, '0')}/${String(v.getUTCMonth() + 1).padStart(2, '0')}/${v.getUTCFullYear()}`
  }
  if (typeof v === 'number') return Number.isInteger(v) ? String(v) : String(v)
  return String(v).trim()
}

/** CSV com ; ou , (o Excel em português salva com ;), aspas e quebra de linha dentro de aspas. */
export function lerCsv(texto: string): string[][] {
  const limpo = texto.replace(/^\uFEFF/, '')
  const primeira = limpo.split(/\r?\n/, 1)[0] ?? ''
  const conta = (c: string) => primeira.split(c).length - 1
  const sep = [';', ',', '\t'].sort((a, b) => conta(b) - conta(a))[0]

  const linhas: string[][] = []
  let linha: string[] = []
  let campo = ''
  let aspas = false
  for (let i = 0; i < limpo.length; i++) {
    const ch = limpo[i]
    if (aspas) {
      if (ch === '"' && limpo[i + 1] === '"') {
        campo += '"'
        i++
      } else if (ch === '"') aspas = false
      else campo += ch
    } else if (ch === '"') aspas = true
    else if (ch === sep) {
      linha.push(campo.trim())
      campo = ''
    } else if (ch === '\n' || ch === '\r') {
      if (ch === '\r' && limpo[i + 1] === '\n') i++
      linha.push(campo.trim())
      linhas.push(linha)
      linha = []
      campo = ''
    } else campo += ch
  }
  if (campo !== '' || linha.length > 0) {
    linha.push(campo.trim())
    linhas.push(linha)
  }
  return linhas.filter((l) => l.some((c) => c !== ''))
}

/** Lê o arquivo e devolve as linhas (a primeira é o cabeçalho). */
export async function lerArquivo(arquivo: File): Promise<string[][]> {
  const nome = arquivo.name.toLowerCase()
  if (nome.endsWith('.xlsx')) {
    const { readSheet } = await import('read-excel-file/browser')
    const dados = await readSheet(arquivo)
    return dados.map((linha) => linha.map(celulaParaTexto)).filter((l) => l.some((c) => c !== ''))
  }
  if (nome.endsWith('.xls')) {
    throw new Error('Arquivos .xls (Excel antigo) não são aceitos. No Excel, use "Salvar como" e escolha .xlsx ou .csv.')
  }
  const bytes = await arquivo.arrayBuffer()
  let texto = new TextDecoder('utf-8').decode(bytes)
  // CSV salvo pelo Excel no Windows costuma vir em Windows-1252: "Jo�o" vira "João"
  if (texto.includes('\uFFFD')) texto = new TextDecoder('windows-1252').decode(bytes)
  return lerCsv(texto)
}

export interface LinhaImportacao {
  linha: number
  nome: string
  cpf: string
  email: string
  telefone: string
  plano: string
  diaVencimento: string
}

/** Monta as linhas para a API. `linha` é o número da linha na planilha (cabeçalho = 1). */
export function montarLinhas(dados: string[][], mapa: Mapeamento): LinhaImportacao[] {
  const pegar = (l: string[], campo: Campo) => (mapa[campo] === null ? '' : (l[mapa[campo]!] ?? '').trim())
  return dados
    .slice(1)
    .map((l, i) => {
      let cpf = pegar(l, 'cpf')
      // CPF guardado como número no Excel perde os zeros à esquerda (01234567890 → 1234567890)
      if (/^\d{9,10}$/.test(cpf)) cpf = cpf.padStart(11, '0')
      return {
        linha: i + 2,
        nome: pegar(l, 'nome'),
        cpf,
        email: pegar(l, 'email'),
        telefone: pegar(l, 'telefone'),
        plano: pegar(l, 'plano'),
        diaVencimento: pegar(l, 'dia'),
      }
    })
    .filter((l) => l.nome !== '' || l.cpf !== '' || l.telefone !== '')
}

export const MODELO_CSV =
  'nome;cpf;email;telefone;plano;dia_vencimento\r\n' +
  'Carla Mendes;529.982.247-25;carla@email.com;(61) 99999-8888;Musculação 3x;10\r\n' +
  'João Pedro Lima;;joao@email.com;(61) 98888-7777;Funcional manhã;5\r\n'
