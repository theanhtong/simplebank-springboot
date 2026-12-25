import type { LucideIcon } from 'lucide-react'
import type { InputHTMLAttributes } from 'react'

interface Props extends Omit<InputHTMLAttributes<HTMLInputElement>, 'onChange'> {
  id: string
  label: string
  icon: LucideIcon
  hint?: string
  errors?: string[]
  onChange: (value: string) => void
}

export default function Field({ id, label, icon: Icon, hint, errors, onChange, ...props }: Props) {
  const message = errors?.join(', ') ?? hint
  return (
    <div>
      <div
        className={`flex rounded-md border shadow-xs focus-within:border-emerald-500 ${errors ? 'border-red-400' : 'border-slate-300'}`}
      >
        <span className="flex w-10 items-center justify-center border-r border-slate-300 text-slate-500">
          <Icon size={16} />
        </span>
        <div className="relative flex-1">
          {/* The placeholder is a space so the label knows when the input is empty. */}
          <input
            id={id}
            required
            placeholder=" "
            aria-invalid={errors !== undefined}
            aria-describedby={message ? `${id}-message` : undefined}
            onChange={(event) => onChange(event.target.value)}
            className="peer w-full rounded-r-md bg-transparent px-3 py-1.5 outline-none"
            {...props}
          />
          <label
            htmlFor={id}
            className="pointer-events-none absolute -top-5 left-3 text-xs text-slate-500 transition-all peer-placeholder-shown:top-1.5 peer-placeholder-shown:text-base peer-focus:-top-5 peer-focus:text-xs"
          >
            {label}
          </label>
        </div>
      </div>
      {message && (
        <p id={`${id}-message`} className={`mt-1 text-sm ${errors ? 'text-red-600' : 'text-slate-500'}`}>
          {message}
        </p>
      )}
    </div>
  )
}
