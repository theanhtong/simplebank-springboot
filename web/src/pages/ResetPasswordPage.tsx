import { Lock } from 'lucide-react'
import { useState } from 'react'
import { useLocation } from 'react-router'
import { resetPassword } from '../api.ts'
import Button from '../components/Button.tsx'
import Card from '../components/Card.tsx'
import Field from '../components/Field.tsx'
import TextLink from '../components/TextLink.tsx'
import { useSubmit } from '../useSubmit.ts'

export default function ResetPasswordPage() {
  const token = new URLSearchParams(useLocation().hash.slice(1)).get('token')
  const [newPassword, setNewPassword] = useState('')
  const [done, setDone] = useState(false)

  const { loading, errors, handleSubmit } = useSubmit(async () => {
    await resetPassword(token!, newPassword)
    setDone(true)
  })

  if (!token) {
    return (
      <Card title="Invalid link">
        <TextLink to="/forgot-password">Ask for a new link</TextLink>
      </Card>
    )
  }

  if (done) {
    return (
      <Card title="Your password was changed">
        <p className="mb-4">You were logged out on every device.</p>
        <TextLink to="/login">Go to login</TextLink>
      </Card>
    )
  }

  return (
    <Card title="Choose a new password">
      <form className="mt-8 flex flex-col gap-4" onSubmit={handleSubmit}>
        <Field
          id="newPassword"
          label="New password"
          icon={Lock}
          type="password"
          autoComplete="new-password"
          hint="At least 8 characters"
          value={newPassword}
          onChange={setNewPassword}
          errors={errors.newPassword}
        />
        <Button loading={loading}>Save</Button>
      </form>
    </Card>
  )
}
