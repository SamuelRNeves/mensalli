import { NavLink, Outlet } from 'react-router-dom'
import { useAuth } from '../auth/AuthContext'

const LINKS = [
  { to: '/', label: 'Visão geral', end: true },
  { to: '/cobrancas', label: 'Cobranças' },
  { to: '/alunos', label: 'Alunos' },
  { to: '/planos', label: 'Planos' },
  { to: '/configuracoes', label: 'Configurações' },
]

export function Layout() {
  const { usuario, sair } = useAuth()
  return (
    <div className="shell">
      <aside className="sidebar">
        <div className="brand">
          <span className="brand-mark">M</span>
          <span className="brand-name">Mensalli</span>
        </div>
        <p className="sidebar-negocio">{usuario?.nomeNegocio}</p>
        <nav>
          {LINKS.map((l) => (
            <NavLink key={l.to} to={l.to} end={l.end} className={({ isActive }) => (isActive ? 'nav active' : 'nav')}>
              {l.label}
            </NavLink>
          ))}
        </nav>
        <div className="sidebar-footer">
          <span>{usuario?.nome}</span>
          <button className="link" onClick={sair}>
            Sair
          </button>
        </div>
      </aside>
      <main className="content">
        <Outlet />
      </main>
    </div>
  )
}
