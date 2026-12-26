import { useCallback, useEffect, useMemo, useState, type ReactNode } from 'react'
import type { TokenResponse } from './api.ts'
import { AuthContext, type Session } from './auth-context.ts'

const STORAGE_KEY = 'otp-account-session'

function loadSession(): Session | null {
  try {
    const raw = sessionStorage.getItem(STORAGE_KEY)
    if (!raw) return null
    const session = JSON.parse(raw) as Session
    return session.expiresAt > Date.now() ? session : null
  } catch {
    return null
  }
}

export function AuthProvider({ children }: { children: ReactNode }) {
  const [session, setSession] = useState<Session | null>(loadSession)

  const signOut = useCallback(() => {
    sessionStorage.removeItem(STORAGE_KEY)
    setSession(null)
  }, [])

  const signIn = useCallback((response: TokenResponse) => {
    const next: Session = {
      token: response.accessToken,
      accountNumber: response.accountNumber,
      expiresAt: Date.now() + response.expiresInSeconds * 1000,
    }
    sessionStorage.setItem(STORAGE_KEY, JSON.stringify(next))
    setSession(next)
  }, [])

  useEffect(() => {
    if (!session) return
    const timer = window.setTimeout(signOut, Math.max(0, session.expiresAt - Date.now()))
    return () => window.clearTimeout(timer)
  }, [session, signOut])

  const value = useMemo(() => ({ session, signIn, signOut }), [session, signIn, signOut])
  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>
}
