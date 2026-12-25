import { IdCard, Lock, Mail, User } from 'lucide-react'
import { useState } from 'react'
import { toast } from 'sonner'
import { changePassword, updateProfile } from '../api.ts'
import { useAuth, useUser } from '../auth.ts'
import Button from '../components/Button.tsx'
import Card from '../components/Card.tsx'
import Field from '../components/Field.tsx'
import { useSubmit } from '../useSubmit.ts'

export default function ProfilePage() {
  const user = useUser()
  return (
    <>
      <Card title="User Profile">
        <p className="mb-2 flex items-center gap-2">
          <User size={16} /> {user.username}
        </p>
        <p className="mb-10 flex items-center gap-2 break-all">
          <Mail size={16} className="shrink-0" /> {user.email}
        </p>
        <FullNameForm />
      </Card>
      <Card title="Change password">
        <PasswordForm />
      </Card>
    </>
  )
}

function FullNameForm() {
  const { setUser } = useAuth()
  const [fullName, setFullName] = useState(useUser().fullName)

  const { loading, errors, handleSubmit } = useSubmit(async () => {
    setUser(await updateProfile(fullName))
    toast.success('Your profile was updated')
  })

  return (
    <form className="flex flex-col gap-4" onSubmit={handleSubmit}>
      <Field
        id="fullName"
        label="Full name"
        icon={IdCard}
        autoComplete="name"
        value={fullName}
        onChange={setFullName}
        errors={errors.fullName}
      />
      <Button loading={loading}>Save</Button>
    </form>
  )
}

function PasswordForm() {
  const [currentPassword, setCurrentPassword] = useState('')
  const [newPassword, setNewPassword] = useState('')

  const { loading, errors, handleSubmit } = useSubmit(async () => {
    await changePassword(currentPassword, newPassword)
    setCurrentPassword('')
    setNewPassword('')
    toast.success('Your password was changed', { description: 'Your other devices were logged out.' })
  })

  return (
    <form className="mt-8 flex flex-col gap-8" onSubmit={handleSubmit}>
      <Field
        id="currentPassword"
        label="Current password"
        icon={Lock}
        type="password"
        autoComplete="current-password"
        value={currentPassword}
        onChange={setCurrentPassword}
        errors={errors.currentPassword}
      />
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
      <Button loading={loading}>Change password</Button>
    </form>
  )
}
