import { createContext, useCallback, useContext, useEffect, useMemo, useState, type ReactNode } from 'react'
import { useQueryClient } from '@tanstack/react-query'
import { api, onAuthLost, refreshSession, setAccessToken } from './api'
import type { AuthResponse, User } from './types'

interface AuthState {
  user: User | null
  loading: boolean
  login: (login: string, password: string) => Promise<void>
  register: (data: { username: string; email: string; password: string; displayName?: string }) => Promise<void>
  logout: () => Promise<void>
  setUser: (user: User) => void
}

const AuthContext = createContext<AuthState | null>(null)

export function AuthProvider({ children }: { children: ReactNode }) {
  const [user, setUser] = useState<User | null>(null)
  const [loading, setLoading] = useState(true)
  const queryClient = useQueryClient()

  // Restore the session from the refresh cookie on page load.
  useEffect(() => {
    refreshSession()
      .then((res) => setUser(res?.user ?? null))
      .finally(() => setLoading(false))
    onAuthLost(() => setUser(null))
  }, [])

  const signedIn = useCallback((res: AuthResponse) => {
    setAccessToken(res.accessToken)
    setUser(res.user)
  }, [])

  const value = useMemo<AuthState>(
    () => ({
      user,
      loading,
      setUser,
      login: async (login, password) => signedIn(await api<AuthResponse>('/auth/login', { method: 'POST', body: { login, password } })),
      register: async (data) => signedIn(await api<AuthResponse>('/auth/register', { method: 'POST', body: data })),
      logout: async () => {
        await api('/auth/logout', { method: 'POST' }).catch(() => {})
        setAccessToken(null)
        setUser(null)
        queryClient.clear()
      },
    }),
    [user, loading, signedIn, queryClient],
  )

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>
}

export function useAuth() {
  const ctx = useContext(AuthContext)
  if (!ctx) throw new Error('useAuth must be used inside AuthProvider')
  return ctx
}

/** The signed-in user; only use on pages behind the login guard. */
export function useMe() {
  const { user } = useAuth()
  if (!user) throw new Error('Not signed in')
  return user
}
