import { IdCard, Lock, Mail, User } from 'lucide-react'
import { useState } from 'react'
import { register } from '../api.ts'
import Button from '../components/Button.tsx'
import Card from '../components/Card.tsx'
import Field from '../components/Field.tsx'
import TextLink from '../components/TextLink.tsx'
import { useSubmit } from '../useSubmit.ts'

export default function RegisterPage() {
  const [username, setUsername] = useState('')
  const [fullName, setFullName] = useState('')
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [done, setDone] = useState(false)

  const { loading, errors, handleSubmit } = useSubmit(async () => {
    await register({ username, password, fullName, email })
    setDone(true)
  })

  if (done) {
    return (
      <Card title="Check your email">
        <p className="mb-4">
          We sent a link to <strong>{email}</strong>. Open it to verify your email, then you can log in.
        </p>
        <p className="flex flex-wrap gap-4 text-sm">
          <TextLink to="/login">Go to login</TextLink>
          <TextLink to="/resend-verification">Resend the email</TextLink>
        </p>
      </Card>
    )
  }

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
        id="fullName"
        label="Full name"
        icon={IdCard}
        autoComplete="name"
        value={fullName}
        onChange={setFullName}
        errors={errors.fullName}
      />
      <Field
        id="email"
        label="Email"
        icon={Mail}
        type="email"
        autoComplete="email"
        hint="You cannot change it later"
        value={email}
        onChange={setEmail}
        errors={errors.email}
      />
      <Field
        id="password"
        label="Password"
        icon={Lock}
        type="password"
        autoComplete="new-password"
        hint="At least 8 characters"
        value={password}
        onChange={setPassword}
        errors={errors.password}
      />
      <Button loading={loading}>Create account</Button>
      <p className="text-center text-sm">
        <TextLink to="/login">I already have an account</TextLink>
      </p>
    </form>
  )
}
