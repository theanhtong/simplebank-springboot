import { forgotPassword } from '../api.ts'
import EmailLinkForm from '../components/EmailLinkForm.tsx'

export default function ForgotPasswordPage() {
  return (
    <EmailLinkForm
      title="Forgot password"
      description="Enter your email and we will send you a link to choose a new password."
      doneMessage="If this email has an account, a link is on its way. It works for 15 minutes."
      requestLink={forgotPassword}
    />
  )
}
