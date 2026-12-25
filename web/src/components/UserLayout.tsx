import { LogOut } from 'lucide-react'
import { NavLink, Outlet } from 'react-router'
import { toast } from 'sonner'
import { isBanker, logout } from '../api.ts'
import { useAuth, useUser } from '../auth.ts'

export default function UserLayout() {
  const { setUser } = useAuth()
  const user = useUser()

  async function handleLogout() {
    try {
      await logout()
      setUser(null)
      toast.success(`Goodbye, ${user.fullName}!`, { description: 'You have successfully logged out.' })
    } catch (error) {
      toast.error('Logout failed', { description: (error as Error).message })
    }
  }

  const links = [
    { to: '/', label: 'Home' },
    { to: '/transfer', label: 'Transfer' },
    ...(isBanker() ? [{ to: '/deposit', label: 'Deposit' }] : []),
    { to: '/profile', label: 'Profile' },
  ]

  return (
    <div className="mx-auto max-w-3xl p-4 sm:p-8">
      <header className="mb-8 flex flex-wrap items-center justify-between gap-x-6 gap-y-3">
        <h1 className="text-2xl font-medium text-brand">Simple Bank</h1>
        <nav className="flex flex-wrap items-center gap-1">
          {links.map((link) => (
            <NavLink
              key={link.to}
              to={link.to}
              className={({ isActive }) =>
                `rounded-md px-3 py-1.5 hover:bg-emerald-50 ${isActive ? 'font-medium text-emerald-600' : ''}`
              }
            >
              {link.label}
            </NavLink>
          ))}
          <button
            onClick={handleLogout}
            className="flex cursor-pointer items-center gap-2 rounded-md px-3 py-1.5 hover:bg-emerald-50"
          >
            <LogOut size={16} /> Logout
          </button>
        </nav>
      </header>
      <main className="flex flex-col gap-6">
        <Outlet />
      </main>
    </div>
  )
}
