import { useState, type FormEvent } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { useAuth } from '../auth/AuthContext'
import { Erro } from '../components/ui'

function AuthShell({ titulo, children }: { titulo: string; children: React.ReactNode }) {
  return (
    <div className="auth">
      <section className="auth-pitch">
        <div className="brand">
          <span className="brand-mark">M</span>
          <span className="brand-name">Mensalli</span>
        </div>
        <h1>Mensalidade em dia, sem correr atrás de aluno.</h1>
        <p>
          Cobranças por Pix e boleto geradas todo mês, baixa automática quando o pagamento cai e, no painel, quem está em
          dia e quem está devendo.
        </p>
      </section>
      <section className="auth-form">
        <h2>{titulo}</h2>
        {children}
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
        <button className="btn btn-primary" disabled={enviando}>
          {enviando ? 'Entrando…' : 'Entrar'}
        </button>
        <p className="muted center">
          Ainda não tem conta? <Link to="/criar-conta">Criar conta grátis</Link>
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
          Senha <span className="muted">(mínimo 8 caracteres)</span>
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
        <button className="btn btn-primary" disabled={enviando}>
          {enviando ? 'Criando…' : 'Criar conta'}
        </button>
        <p className="muted center">
          Já tem conta? <Link to="/entrar">Entrar</Link>
        </p>
      </form>
    </AuthShell>
  )
}
