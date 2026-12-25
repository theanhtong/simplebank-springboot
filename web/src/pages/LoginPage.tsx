import { Lock, User } from 'lucide-react'
import { useState } from 'react'
import { toast } from 'sonner'
import { login } from '../api.ts'
import { useAuth } from '../auth.ts'
import Button from '../components/Button.tsx'
import Field from '../components/Field.tsx'
import TextLink from '../components/TextLink.tsx'
import { useSubmit } from '../useSubmit.ts'

export default function LoginPage() {
  const { setUser } = useAuth()
  const [username, setUsername] = useState('')
  const [password, setPassword] = useState('')

  const { loading, errors, handleSubmit } = useSubmit(async () => {
    const user = await login(username, password)
    setUser(user)
    toast.success(`Hello, ${user.fullName}!`, { description: 'You have successfully logged in.' })
  })

  return (
    <form className="flex flex-col gap-8" onSubmit={handleSubmit}>
      <Field
        id="username"
        label="Username"
        icon={User}
        autoComplete="username"
        value={username}
        onChange={setUsername}
        errors={errors.username}
      />
      <Field
        id="password"
        label="Password"
        icon={Lock}
        type="password"
        autoComplete="current-password"
        value={password}
        onChange={setPassword}
        errors={errors.password}
      />
      <Button loading={loading}>Login</Button>
      <p className="flex flex-wrap justify-center gap-x-4 gap-y-2 text-sm">
        <TextLink to="/register">Create an account</TextLink>
        <TextLink to="/forgot-password">Forgot password?</TextLink>
        <TextLink to="/resend-verification">Resend verification email</TextLink>
      </p>
    </form>
  )
}
