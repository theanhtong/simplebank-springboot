import { Mail } from 'lucide-react'
import { useState } from 'react'
import { useSubmit } from '../useSubmit.ts'
import Button from './Button.tsx'
import Card from './Card.tsx'
import Field from './Field.tsx'
import TextLink from './TextLink.tsx'

interface Props {
  title: string
  description: string
  doneMessage: string
  requestLink: (email: string) => Promise<void>
}

export default function EmailLinkForm({ title, description, doneMessage, requestLink }: Props) {
  const [email, setEmail] = useState('')
  const [done, setDone] = useState(false)

  const { loading, errors, handleSubmit } = useSubmit(async () => {
    await requestLink(email)
    setDone(true)
  })

  return (
    <Card title={title}>
      {done ? (
        <p className="mb-4">{doneMessage}</p>
      ) : (
        <form className="mb-4 flex flex-col gap-4" onSubmit={handleSubmit}>
          <p className="mb-4">{description}</p>
          <Field
            id="email"
            label="Email"
            icon={Mail}
            type="email"
            autoComplete="email"
            value={email}
            onChange={setEmail}
            errors={errors.email}
          />
          <Button loading={loading}>Send link</Button>
        </form>
      )}
      <p className="text-sm">
        <TextLink to="/login">Back to login</TextLink>
      </p>
    </Card>
  )
}
