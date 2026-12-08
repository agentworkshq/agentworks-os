import { type FormEvent, useState } from 'react'
import { Link } from 'react-router'
import { AuthCard } from '@/components/AuthCard'
import { AuthLayout } from '@/components/AuthLayout'
import { FormAlert } from '@/components/FormAlert'
import { FormField } from '@/components/FormField'
import { SubmitButton } from '@/components/SubmitButton'
import { toFormErrors } from '@/lib/formErrors'
import { useForgotPassword } from '../auth'

const labels = { email: 'Email' }

export function ForgotPasswordPage() {
  const [email, setEmail] = useState('')
  const request = useForgotPassword()
  const errors = toFormErrors(request.error, labels)

  function handleSubmit(event: FormEvent) {
    event.preventDefault()
    request.mutate(email)
  }

  const footer = (
    <Link to="/login" className="font-semibold text-link hover:underline">
      Back to login
    </Link>
  )

  return (
    <AuthLayout>
      {request.isSuccess ? (
        <AuthCard
          title="Check your email"
          subtitle={`If an account exists for ${request.variables}, we have sent it a link to set a new password.`}
          footer={footer}
        />
      ) : (
        <AuthCard
          title="Forgot your password?"
          subtitle="Enter your email and we will send you a link to set a new one."
          alert={errors.general && <FormAlert title={errors.general} />}
          footer={footer}
        >
          <form noValidate className="space-y-4" onSubmit={handleSubmit}>
            <FormField
              label="Work email"
              name="email"
              type="email"
              autoComplete="email"
              placeholder="you@company.com"
              value={email}
              onValueChange={setEmail}
              error={errors.fields.email}
            />
            <SubmitButton pending={request.isPending} pendingLabel="Sending…">
              Send reset link
            </SubmitButton>
          </form>
        </AuthCard>
      )}
    </AuthLayout>
  )
}
