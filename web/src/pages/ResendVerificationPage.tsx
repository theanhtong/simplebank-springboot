import { resendVerification } from '../api.ts'
import EmailLinkForm from '../components/EmailLinkForm.tsx'

export default function ResendVerificationPage() {
  return (
    <EmailLinkForm
      title="Verify your email"
      description="Enter the email you registered with and we will send you a new link."
      doneMessage="If this email still needs to be verified, a link is on its way. It works for 15 minutes."
      requestLink={resendVerification}
    />
  )
}
