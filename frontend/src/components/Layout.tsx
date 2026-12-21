import { useState } from 'react'
import { Link, NavLink, Outlet, useLocation } from 'react-router-dom'
import { useAuth } from '../auth/AuthContext'
import { IconeAlunos, IconeCobrancas, IconeMais, IconeResumo, IconeSeta } from './icones'
import { Logo, Modal } from './ui'

const LINKS = [
  { to: '/', label: 'Resumo', end: true },
  { to: '/cobrancas', label: 'Cobranças' },
  { to: '/alunos', label: 'Alunos' },
  { to: '/planos', label: 'Planos' },
  { to: '/lembretes', label: 'Lembretes' },
  { to: '/configuracoes', label: 'Configurações' },
]

function iniciais(nome: string | undefined) {
  if (!nome) return ''
  const partes = nome.trim().split(/\s+/)
  return (partes[0][0] + (partes.length > 1 ? partes[partes.length - 1][0] : '')).toUpperCase()
}

export function Layout() {
  const { usuario, sair } = useAuth()
  const [menuAberto, setMenuAberto] = useState(false)
  const { pathname } = useLocation()
  const emMais = ['/planos', '/lembretes', '/configuracoes'].some((p) => pathname.startsWith(p))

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

      {/* Barra inferior: só aparece no celular */}
      <nav className="tabbar" aria-label="Principal">
        <NavLink to="/" end className={({ isActive }) => (isActive ? 'tab-item ativo' : 'tab-item')}>
          <IconeResumo />
          Resumo
        </NavLink>
        <NavLink to="/cobrancas" className={({ isActive }) => (isActive ? 'tab-item ativo' : 'tab-item')}>
          <IconeCobrancas />
          Cobranças
        </NavLink>
        <NavLink to="/alunos" className={({ isActive }) => (isActive ? 'tab-item ativo' : 'tab-item')}>
          <IconeAlunos />
          Alunos
        </NavLink>
        <button className={emMais ? 'tab-item ativo' : 'tab-item'} onClick={() => setMenuAberto(true)}>
          <IconeMais />
          Mais
        </button>
      </nav>

      <Modal titulo={usuario?.nomeNegocio ?? 'Menu'} aberto={menuAberto} onFechar={() => setMenuAberto(false)}>
        <div className="folha-lista">
          <Link to="/planos" className="folha-item" onClick={() => setMenuAberto(false)}>
            Planos
            <IconeSeta />
          </Link>
          <Link to="/lembretes" className="folha-item" onClick={() => setMenuAberto(false)}>
            Lembretes automáticos
            <IconeSeta />
          </Link>
          <Link to="/configuracoes" className="folha-item" onClick={() => setMenuAberto(false)}>
            Configurações e Asaas
            <IconeSeta />
          </Link>
          <button className="folha-item folha-item-perigo" onClick={sair}>
            Sair da conta
          </button>
        </div>
        <p className="folha-rodape">
          Conectado como {usuario?.nome} ({usuario?.email})
        </p>
      </Modal>
    </div>
  )
}
