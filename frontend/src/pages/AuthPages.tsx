import { useState, type FormEvent } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { useAuth } from '../auth/AuthContext'
import { Erro, Logo } from '../components/ui'

const EXEMPLO = [
  { nome: 'Carla Mendes', detalhe: 'Pix recebido', valor: 'R$ 150,00', classe: 'ex-pago' },
  { nome: 'João Pedro Lima', detalhe: 'Boleto recebido', valor: 'R$ 180,00', classe: 'ex-pago' },
  { nome: 'Rafael Souza', detalhe: 'Venceu há 3 dias', valor: 'R$ 150,00', classe: 'ex-atraso' },
  { nome: 'Mariana Costa', detalhe: 'Vence amanhã', valor: 'R$ 220,00', classe: 'ex-aberto' },
]

function AuthShell({ titulo, children }: { titulo: string; children: React.ReactNode }) {
  return (
    <div className="acesso">
      <section className="acesso-marca">
        <Logo claro />
        <div className="acesso-texto">
          <h1>As mensalidades dos seus alunos, organizadas como um extrato.</h1>
          <p>
            O Mensalli gera a cobrança de cada mês, envia Pix e boleto pelo Asaas e marca como paga sozinho. Você só olha
            quem ainda falta pagar.
          </p>
        </div>
        <div className="acesso-exemplo" aria-hidden="true">
          <p className="acesso-exemplo-titulo">Hoje</p>
          {EXEMPLO.map((e) => (
            <div key={e.nome} className={`acesso-linha ${e.classe}`}>
              <span>
                <strong>{e.nome}</strong>
                <small>{e.detalhe}</small>
              </span>
              <span className="acesso-valor">{e.valor}</span>
            </div>
          ))}
        </div>
      </section>
      <section className="acesso-form">
        <div className="acesso-form-inner">
          <h2>{titulo}</h2>
          {children}
        </div>
      </section>
    </div>
  )
}

export function Login() {
  const { entrar } = useAuth()
  const navigate = useNavigate()
  const [email, setEmail] = useState('')
  const [senha, setSenha] = useState('')
  const [erro, setErro] = useState<unknown>(null)
  const [enviando, setEnviando] = useState(false)

  async function submit(e: FormEvent) {
    e.preventDefault()
    setEnviando(true)
    setErro(null)
    try {
      await entrar(email, senha)
      navigate('/')
    } catch (err) {
      setErro(err)
    } finally {
      setEnviando(false)
    }
  }

  return (
    <AuthShell titulo="Entrar">
      <form onSubmit={submit} className="form">
        <label>
          E-mail
          <input type="email" required autoComplete="email" value={email} onChange={(e) => setEmail(e.target.value)} />
        </label>
        <label>
          Senha
          <input
            type="password"
            required
            autoComplete="current-password"
            value={senha}
            onChange={(e) => setSenha(e.target.value)}
          />
        </label>
        <Erro erro={erro} />
        <button className="btn btn-pri btn-largo" disabled={enviando}>
          {enviando ? 'Entrando…' : 'Entrar'}
        </button>
        <p className="acesso-alt">
          Ainda não tem conta? <Link to="/criar-conta">Criar conta</Link>
        </p>
      </form>
    </AuthShell>
  )
}

export function Registrar() {
  const { registrar } = useAuth()
  const navigate = useNavigate()
  const [dados, setDados] = useState({ nomeNegocio: '', nome: '', email: '', senha: '' })
  const [erro, setErro] = useState<unknown>(null)
  const [enviando, setEnviando] = useState(false)
  const set = (k: keyof typeof dados) => (e: React.ChangeEvent<HTMLInputElement>) =>
    setDados({ ...dados, [k]: e.target.value })

  async function submit(e: FormEvent) {
    e.preventDefault()
    setEnviando(true)
    setErro(null)
    try {
      await registrar(dados)
      navigate('/planos')
    } catch (err) {
      setErro(err)
    } finally {
      setEnviando(false)
    }
  }

  return (
    <AuthShell titulo="Criar conta">
      <form onSubmit={submit} className="form">
        <label>
          Nome do negócio
          <input required placeholder="Ex.: Studio Movimento" value={dados.nomeNegocio} onChange={set('nomeNegocio')} />
        </label>
        <label>
          Seu nome
          <input required autoComplete="name" value={dados.nome} onChange={set('nome')} />
        </label>
        <label>
          E-mail
          <input type="email" required autoComplete="email" value={dados.email} onChange={set('email')} />
        </label>
        <label>
          Senha <span className="suave">(mínimo 8 caracteres)</span>
          <input
            type="password"
            required
            minLength={8}
            autoComplete="new-password"
            value={dados.senha}
            onChange={set('senha')}
          />
        </label>
        <Erro erro={erro} />
        <button className="btn btn-pri btn-largo" disabled={enviando}>
          {enviando ? 'Criando…' : 'Criar conta'}
        </button>
        <p className="acesso-alt">
          Já tem conta? <Link to="/entrar">Entrar</Link>
        </p>
      </form>
    </AuthShell>
  )
}
