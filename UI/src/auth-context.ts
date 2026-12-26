import { createContext, useContext } from 'react'
import type { TokenResponse } from './api.ts'

export interface Session {
  token: string
  accountNumber: string
  expiresAt: number
}

export interface AuthContextValue {
  session: Session | null
  signIn: (response: TokenResponse) => void
  signOut: () => void
}

export const AuthContext = createContext<AuthContextValue | null>(null)

export function useAuth(): AuthContextValue {
  const value = useContext(AuthContext)
  if (!value) throw new Error('useAuth must be used inside <AuthProvider>')
  return value
}
