import { NavLink, Outlet } from 'react-router-dom'
import { useAuth } from '../auth/AuthContext'
import { Logo } from './ui'

const LINKS = [
  { to: '/', label: 'Resumo', end: true },
  { to: '/cobrancas', label: 'Cobranças' },
  { to: '/alunos', label: 'Alunos' },
  { to: '/planos', label: 'Planos' },
  { to: '/configuracoes', label: 'Configurações' },
]

function iniciais(nome: string | undefined) {
  if (!nome) return ''
  const partes = nome.trim().split(/\s+/)
  return (partes[0][0] + (partes.length > 1 ? partes[partes.length - 1][0] : '')).toUpperCase()
}

export function Layout() {
  const { usuario, sair } = useAuth()
  return (
    <div className="app">
      <header className="topbar">
        <div className="topbar-inner">
          <Logo claro />
          <nav className="topnav" aria-label="Principal">
            {LINKS.map((l) => (
              <NavLink key={l.to} to={l.to} end={l.end} className={({ isActive }) => (isActive ? 'topnav-link ativo' : 'topnav-link')}>
                {l.label}
              </NavLink>
            ))}
          </nav>
          <div className="conta">
            <div className="conta-texto">
              <span className="conta-negocio">{usuario?.nomeNegocio}</span>
              <button className="conta-sair" onClick={sair}>
                Sair
              </button>
            </div>
            <span className="avatar" aria-hidden="true">
              {iniciais(usuario?.nome)}
            </span>
          </div>
        </div>
      </header>
      <main className="pagina">
        <Outlet />
      </main>
    </div>
  )
}
