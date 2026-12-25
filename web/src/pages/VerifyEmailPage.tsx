import { useState } from 'react'
import { useSearchParams } from 'react-router'
import { verifyEmail } from '../api.ts'
import Button from '../components/Button.tsx'
import Card from '../components/Card.tsx'
import TextLink from '../components/TextLink.tsx'
import { useSubmit } from '../useSubmit.ts'

export default function VerifyEmailPage() {
  const [params] = useSearchParams()
  const [done, setDone] = useState(false)

  const { loading, handleSubmit } = useSubmit(async () => {
    await verifyEmail(params.get('token') ?? '')
    setDone(true)
  })

  if (done) {
    return (
      <Card title="Your email is verified">
        <p className="mb-4">Your bank account is ready.</p>
        <TextLink to="/login">Go to login</TextLink>
      </Card>
    )
  }

  // The link works only once, so wait for a click instead of using it when the page loads.
  return (
    <Card title="Verify your email">
      <form className="flex flex-col gap-4" onSubmit={handleSubmit}>
        <p>Click the button to finish creating your account.</p>
        <Button loading={loading}>Verify my email</Button>
      </form>
    </Card>
  )
}
