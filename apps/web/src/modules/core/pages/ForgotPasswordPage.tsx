import { type FormEvent, useRef, useState } from 'react'
import { Link } from 'react-router'
import { AuthCard } from '@/components/AuthCard'
import { AuthLayout } from '@/components/AuthLayout'
import { FormAlert } from '@/components/FormAlert'
import { FormField } from '@/components/FormField'
import { SubmitButton } from '@/components/SubmitButton'
import { ApiException } from '@/lib/api'
import { toastError } from '@/lib/notify'
import { useForgotPassword } from '../auth'

const hasStatus = (error: Error | null, status: number) => error instanceof ApiException && error.httpStatus === status

export function ForgotPasswordPage() {
  const [email, setEmail] = useState('')
  const [emailError, setEmailError] = useState<string>()
  const form = useRef<HTMLFormElement>(null)
  const request = useForgotPassword()

  const isLimited = hasStatus(request.error, 429)
  const isUnreachable = hasStatus(request.error, 0)
  // Any other answer reads the same, so that it says nothing about who has an account.
  const isAnswered = request.isSuccess || (request.isError && !isLimited && !isUnreachable)

  function handleSubmit(event: FormEvent) {
    event.preventDefault()
    // Checked here, because the answer of the API is not shown.
    if (!email || !form.current?.checkValidity()) {
      setEmailError('Enter a valid email address.')
      return
    }
    setEmailError(undefined)
    request.mutate(email, {
      onError: (error) => {
        if (hasStatus(error, 0)) toastError(error, 'forgot-password')
      },
    })
  }

  const footer = (
    <Link to="/login" className="font-semibold text-link hover:underline">
      Back to login
    </Link>
  )

  return (
    <AuthLayout>
      {isAnswered ? (
        <AuthCard
          title="Check your email"
          subtitle="If an account exists for that email, a reset link has been sent."
          footer={footer}
        />
      ) : (
        <AuthCard
          title="Forgot your password?"
          subtitle="Enter your email and we will send you a link to set a new one."
          alert={isLimited && <FormAlert title={request.error!.message} />}
          footer={footer}
        >
          <form ref={form} noValidate className="space-y-4" onSubmit={handleSubmit}>
            <FormField
              label="Work email"
              name="email"
              type="email"
              autoComplete="email"
              placeholder="you@company.com"
              value={email}
              onValueChange={setEmail}
              error={emailError}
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
