import { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react'
import { api, getToken, setToken } from './api'

const AuthContext = createContext(null)

export function AuthProvider({ children }) {
  const [profile, setProfile] = useState(null)
  const [ready, setReady] = useState(false)

  useEffect(() => {
    let cancelled = false
    async function boot() {
      if (!getToken()) {
        setReady(true)
        return
      }
      try {
        const me = await api.me()
        if (!cancelled) setProfile(me)
      } catch {
        setToken(null)
      } finally {
        if (!cancelled) setReady(true)
      }
    }
    boot()
    return () => {
      cancelled = true
    }
  }, [])

  const signIn = useCallback(async (body) => {
    const result = await api.login(body)
    setToken(result.token)
    setProfile(result.profile)
    return result.profile
  }, [])

  const verify = useCallback(async (body) => {
    const result = await api.verifyOtp(body)
    setToken(result.token)
    setProfile(result.profile)
    return result.profile
  }, [])

  const signOut = useCallback(() => {
    setToken(null)
    setProfile(null)
    // The service worker keeps the last successful response for every API read, and that
    // includes signed-in reads (notifications, saved items, /auth/me). On a shared phone —
    // the normal case for this audience — leaving them cached would show the next person
    // the previous one's data while offline. Signing out clears that cache.
    if ('caches' in window) {
      caches.keys().then((keys) => {
        keys.filter((k) => k.startsWith('krishi-data')).forEach((k) => caches.delete(k))
      })
    }
  }, [])

  const refresh = useCallback(async () => {
    if (!getToken()) return null
    const me = await api.me()
    setProfile(me)
    return me
  }, [])

  const value = useMemo(
    () => ({
      profile,
      ready,
      signIn,
      verify,
      signOut,
      refresh,
      signedIn: Boolean(profile),
      // Mirrors Vocab.MODERATOR_ROLES on the server. This only hides controls; the server
      // enforces the same rule on every write, which is the check that actually counts.
      canModerate: Boolean(profile?.canModerate),
    }),
    [profile, ready, signIn, verify, signOut, refresh],
  )

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>
}

export function useAuth() {
  const ctx = useContext(AuthContext)
  if (!ctx) throw new Error('useAuth must be used inside AuthProvider')
  return ctx
}
