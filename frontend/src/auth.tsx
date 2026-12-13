import { createContext, useCallback, useContext, useMemo, useState } from 'react'
import type { ReactNode } from 'react'
import { api, forget, remember, savedToken, savedUser } from './api'
import type { LoginResponse, Role, SignedInUser } from './api'

interface AuthState {
  user: SignedInUser | null
  signIn: (email: string, password: string) => Promise<void>
  signOut: () => void
  is: (...roles: Role[]) => boolean
}

const AuthContext = createContext<AuthState | null>(null)

export function AuthProvider({ children }: { children: ReactNode }) {
  const [user, setUser] = useState<SignedInUser | null>(() =>
    savedToken() ? savedUser() : null,
  )

  const signIn = useCallback(async (email: string, password: string) => {
    const result = await api.post<LoginResponse>('/api/auth/login', { email, password })
    remember(result.token, result.user)
    setUser(result.user)
  }, [])

  const signOut = useCallback(() => {
    forget()
    setUser(null)
  }, [])

  const value = useMemo<AuthState>(
    () => ({
      user,
      signIn,
      signOut,
      is: (...roles: Role[]) => (user ? roles.includes(user.role) : false),
    }),
    [user, signIn, signOut],
  )

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>
}

export function useAuth(): AuthState {
  const context = useContext(AuthContext)
  if (!context) throw new Error('useAuth must be used inside AuthProvider')
  return context
}
