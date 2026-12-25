import { Link } from 'react-router'

export default function TextLink({ to, children }: { to: string; children: string }) {
  return (
    <Link to={to} className="rounded-sm p-0.5 text-emerald-600 transition-colors hover:bg-emerald-100">
      {children}
    </Link>
  )
}
