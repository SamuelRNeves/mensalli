import { Navigate, Route, Routes, useLocation } from 'react-router-dom'
import { useAuth } from './auth/AuthContext'
import { Layout } from './components/Layout'
import { Alunos } from './pages/Alunos'
import { Login, Registrar } from './pages/AuthPages'
import { Cobrancas } from './pages/Cobrancas'
import { Configuracoes } from './pages/Configuracoes'
import { Dashboard } from './pages/Dashboard'
import { ImportarAlunos } from './pages/ImportarAlunos'
import { MatriculaPublica } from './pages/MatriculaPublica'
import { Lembretes } from './pages/Lembretes'
import { Planos } from './pages/Planos'

export default function App() {
  const { usuario, carregando } = useAuth()
  const { pathname } = useLocation()

  // Página pública de matrícula: abre igual para quem está logado ou não
  if (pathname.startsWith('/matricula/')) {
    return (
      <Routes>
        <Route path="/matricula/:slug" element={<MatriculaPublica />} />
      </Routes>
    )
  }

  if (carregando) return <div className="carregando">Carregando…</div>

  if (!usuario) {
    return (
      <Routes>
        <Route path="/entrar" element={<Login />} />
        <Route path="/criar-conta" element={<Registrar />} />
        <Route path="*" element={<Navigate to="/entrar" replace />} />
      </Routes>
    )
  }

  return (
    <Routes>
      <Route element={<Layout />}>
        <Route index element={<Dashboard />} />
        <Route path="cobrancas" element={<Cobrancas />} />
        <Route path="alunos" element={<Alunos />} />
        <Route path="alunos/importar" element={<ImportarAlunos />} />
        <Route path="planos" element={<Planos />} />
        <Route path="lembretes" element={<Lembretes />} />
        <Route path="configuracoes" element={<Configuracoes />} />
      </Route>
      <Route path="*" element={<Navigate to="/" replace />} />
    </Routes>
  )
}
