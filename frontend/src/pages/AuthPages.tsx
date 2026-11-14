import { useState, type FormEvent, type ReactNode } from 'react'
import { Link } from 'react-router'
import { useAuth } from '../lib/auth'

function AuthCard({ title, children, footer }: { title: string; children: ReactNode; footer: ReactNode }) {
  return (
    <div className="flex min-h-screen items-center justify-center px-4">
      <div className="w-full max-w-sm">
        <div className="mb-6 text-center text-4xl font-black text-sky-600">social</div>
        <div className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm">
          <h1 className="mb-4 text-xl font-bold">{title}</h1>
          {children}
        </div>
        <p className="mt-4 text-center text-sm text-slate-600">{footer}</p>
      </div>
    </div>
  )
}

const input = 'w-full rounded-lg border border-slate-300 px-3 py-2 outline-none focus:border-sky-500'
const button = 'w-full rounded-full bg-sky-500 py-2 font-semibold text-white hover:bg-sky-600 disabled:opacity-50'

function useSubmit(action: () => Promise<void>) {
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)
  const onSubmit = async (e: FormEvent) => {
    e.preventDefault()
    setError('')
    setBusy(true)
    try {
      await action()
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Something went wrong')
    } finally {
      setBusy(false)
    }
  }
  return { error, busy, onSubmit }
}

export function LoginPage() {
  const { login } = useAuth()
  const [form, setForm] = useState({ login: '', password: '' })
  const { error, busy, onSubmit } = useSubmit(() => login(form.login, form.password))

  return (
    <AuthCard title="Log in" footer={<>No account? <Link to="/register" className="text-sky-600 hover:underline">Sign up</Link></>}>
      <form onSubmit={onSubmit} className="space-y-3">
        <input className={input} placeholder="Username or email" autoComplete="username" value={form.login} onChange={(e) => setForm({ ...form, login: e.target.value })} />
        <input className={input} placeholder="Password" type="password" autoComplete="current-password" value={form.password} onChange={(e) => setForm({ ...form, password: e.target.value })} />
        {error && <p className="text-sm text-rose-600">{error}</p>}
        <button className={button} disabled={busy || !form.login || !form.password}>Log in</button>
      </form>
    </AuthCard>
  )
}

export function RegisterPage() {
  const { register } = useAuth()
  const [form, setForm] = useState({ username: '', displayName: '', email: '', password: '' })
  const { error, busy, onSubmit } = useSubmit(() => register(form))
  const set = (key: keyof typeof form) => (e: React.ChangeEvent<HTMLInputElement>) => setForm({ ...form, [key]: e.target.value })

  return (
    <AuthCard title="Create your account" footer={<>Have an account? <Link to="/login" className="text-sky-600 hover:underline">Log in</Link></>}>
      <form onSubmit={onSubmit} className="space-y-3">
        <input className={input} placeholder="Username (letters, digits, _)" autoComplete="username" value={form.username} onChange={set('username')} />
        <input className={input} placeholder="Display name (optional)" value={form.displayName} onChange={set('displayName')} />
        <input className={input} placeholder="Email" type="email" autoComplete="email" value={form.email} onChange={set('email')} />
        <input className={input} placeholder="Password (at least 8 characters)" type="password" autoComplete="new-password" value={form.password} onChange={set('password')} />
        {error && <p className="text-sm text-rose-600">{error}</p>}
        <button className={button} disabled={busy || !form.username || !form.email || form.password.length < 8}>Sign up</button>
      </form>
    </AuthCard>
  )
}
