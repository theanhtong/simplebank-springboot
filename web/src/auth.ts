import { createContext, useContext } from 'react'
import type { User } from './api.ts'

interface Auth {
  user: User | null
  loading: boolean
  setUser: (user: User | null) => void
}

export const AuthContext = createContext<Auth | null>(null)

export function useAuth(): Auth {
  return useContext(AuthContext)!
}

// For pages that are only shown after login.
export function useUser(): User {
  return useAuth().user!
}
