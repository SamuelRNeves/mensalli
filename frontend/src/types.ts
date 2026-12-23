export type FormaPagamento = 'INDEFINIDA' | 'PIX' | 'BOLETO'
export type StatusCobranca = 'PENDENTE' | 'PAGA' | 'VENCIDA' | 'CANCELADA' | 'ESTORNADA'
export type AsaasAmbiente = 'SANDBOX' | 'PRODUCAO'

export interface Usuario {
  id: string
  nome: string
  email: string
  tenantId: string
  nomeNegocio: string
}

export interface TokenResponse {
  token: string
  usuario: Usuario
}

export interface Plano {
  id: string
  nome: string
  valor: number
  periodicidadeMeses: number
  ativo: boolean
}

export interface Aluno {
  id: string
  nome: string
  cpf: string | null
  email: string | null
  telefone: string | null
  ativo: boolean
  assinatura: { id: string; plano: string; valor: number; diaVencimento: number } | null
  /** total em atraso; null quando está em dia */
  emAtraso: number | null
  origem: 'MANUAL' | 'LINK' | 'IMPORTACAO'
  criadoEm: string
}

export interface Assinatura {
  id: string
  alunoId: string
  aluno: string
  planoId: string
  plano: string
  valor: number
  periodicidadeMeses: number
  diaVencimento: number
  formaPagamento: FormaPagamento
  status: 'ATIVA' | 'CANCELADA'
  inicio: string
}

export interface Cobranca {
  id: string
  alunoId: string
  aluno: string
  telefone: string | null
  valor: number
  vencimento: string
  competencia: string
  status: StatusCobranca
  formaPagamento: FormaPagamento
  linkPagamento: string | null
  pagoEm: string | null
  pagamentoManual: boolean
  erroIntegracao: string | null
}

export interface Inadimplente {
  alunoId: string
  nome: string
  telefone: string | null
  cobrancas: number
  total: number
  vencimentoMaisAntigo: string
}

export interface Dashboard {
  competencia: string
  recebidoNoMes: number
  aReceberNoMes: number
  totalVencido: number
  alunosAtivos: number
  receitaMensalPrevista: number
  inadimplentes: Inadimplente[]
  historico: MesHistorico[]
  receitaPorPlano: ReceitaPlano[]
}

export interface MesHistorico {
  competencia: string
  pago: number
  aVencer: number
  emAtraso: number
}

export interface ReceitaPlano {
  planoId: string
  plano: string
  alunos: number
  receitaMensal: number
}

export interface Configuracao {
  nomeNegocio: string
  asaasConfigurado: boolean
  asaasAmbiente: AsaasAmbiente
  webhookUrl: string
  webhookToken: string
}

export interface ResultadoGeracao {
  geradas: number
  enviadasAsaas: number
  vencidasMarcadas: number
}

export type EtapaLembrete = 'ANTES' | 'NO_DIA' | 'ATRASO_1' | 'ATRASO_2' | 'RECIBO'

export interface Regua {
  ativa: boolean
  diasAntes: number
  noDia: boolean
  atrasoDias1: number
  atrasoDias2: number
  recibo: boolean
  /** false = sem servidor de e-mail configurado: lembretes só ficam registrados */
  envioReal: boolean
  alunosSemEmail: number
}

export interface HistoricoLembrete {
  id: string
  enviadoEm: string
  etapa: EtapaLembrete
  status: 'PENDENTE' | 'ENVIADO' | 'SIMULADO' | 'FALHOU'
  destino: string
  erro: string | null
  aluno: string
}

export interface LinkMatricula {
  slug: string
  ativo: boolean
}

export interface PaginaMatricula {
  negocio: string
  planos: { id: string; nome: string; valor: number; periodicidadeMeses: number }[]
  diasVencimento: number[]
}

export interface MatriculaConcluida {
  negocio: string
  aluno: string
  plano: string
  valor: number
  primeiroVencimento: string
  primeiraCobranca: { vencimento: string; valor: number; linkPagamento: string | null } | null
}

export interface ResultadoImportacao {
  importados: number
  comPlano: number
  erros: { linha: number; nome: string; motivo: string }[]
  ignorados: { linha: number; nome: string; motivo: string }[]
  avisos: { linha: number; nome: string; motivo: string }[]
}
