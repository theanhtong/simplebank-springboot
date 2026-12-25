import type { ButtonHTMLAttributes } from 'react'

interface Props extends ButtonHTMLAttributes<HTMLButtonElement> {
  loading?: boolean
}

export default function Button({ loading = false, className = '', ...props }: Props) {
  return (
    <button
      disabled={loading}
      className={`inline-flex cursor-pointer items-center justify-center gap-2 rounded-md bg-emerald-500 px-4 py-1.5 font-medium text-white transition-colors hover:bg-emerald-600 focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-emerald-500 disabled:cursor-default disabled:opacity-60 ${className}`}
      {...props}
    />
  )
}
