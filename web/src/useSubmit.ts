import { useState, type FormEvent } from 'react'
import { toast } from 'sonner'
import { ApiError, type FieldErrors } from './api.ts'

// Shows errors about a field under that field, and any other error as a toast.
export function useSubmit(action: () => Promise<void>) {
  const [loading, setLoading] = useState(false)
  const [errors, setErrors] = useState<FieldErrors>({})

  async function handleSubmit(event: FormEvent) {
    event.preventDefault()
    setLoading(true)
    setErrors({})
    try {
      await action()
    } catch (error) {
      if (!(error instanceof ApiError)) throw error
      setErrors(error.fields)
      if (Object.keys(error.fields).length === 0) toast.error(error.message)
    } finally {
      setLoading(false)
    }
  }

  return { loading, errors, handleSubmit }
}
