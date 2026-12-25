import { useEffect, useState, type ReactNode } from 'react'
import { toast } from 'sonner'
import { ApiError, getProfile, hasSession, setSessionExpiredHandler, type User } from './api.ts'
import { AuthContext } from './auth.ts'

export default function AuthProvider({ children }: { children: ReactNode }) {
  const [user, setUser] = useState<User | null>(null)
  const [loading, setLoading] = useState(hasSession)

  useEffect(() => {
    setSessionExpiredHandler(() => {
      setUser(null)
      toast.error('Your session has ended', { id: 'session', description: 'Please log in again.' })
    })
    if (!hasSession()) return
    getProfile()
      .then(setUser)
      .catch((error: ApiError) => {
        if (error.status !== 401) toast.error(error.message, { id: 'session' })
      })
      .finally(() => setLoading(false))
  }, [])

  return <AuthContext value={{ user, loading, setUser }}>{children}</AuthContext>
}
