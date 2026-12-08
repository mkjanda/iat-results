import { Login } from './pages/Login'
import { Results } from './pages/Results'
import { useSession } from './auth/session'

export function App() {
  const { status } = useSession()
  if (status === 'checking') {
    return <main className="p-6 text-sm text-stone-700">Checking session…</main>
  }
  return status === 'signed-in' ? <Results /> : <Login />
}
