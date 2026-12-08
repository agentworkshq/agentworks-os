import { type FormEvent, useState } from 'react'
import { Link, useSearchParams } from 'react-router'
import { AuthCard } from '@/components/AuthCard'
import { AuthLayout } from '@/components/AuthLayout'
import { FormAlert } from '@/components/FormAlert'
import { FormField } from '@/components/FormField'
import { LoadingScreen } from '@/components/LoadingScreen'
import { SubmitButton } from '@/components/SubmitButton'
import { Button } from '@/components/ui/button'
import { ApiException } from '@/lib/api'
import { toFormErrors } from '@/lib/formErrors'
import { useCurrentUser, useResetPassword } from '../auth'

const labels = { password: 'Password' }

/** Where a password reset link leads. */
export function ResetPasswordPage() {
  const [searchParams] = useSearchParams()
  const token = searchParams.get('token') ?? ''
  const [password, setPassword] = useState('')
  const reset = useResetPassword()
  const errors = toFormErrors(reset.error, labels)
  // The first answer of the API also brings the CSRF cookie that submitting needs.
  const { isFetched } = useCurrentUser()

  function handleSubmit(event: FormEvent) {
    event.preventDefault()
    reset.mutate({ token, password })
  }

  let content
  if (reset.isSuccess) {
    content = (
      <AuthCard title="Password changed" subtitle="You can now log in with your new password.">
        <Button asChild size="lg" className="w-full">
          <Link to="/login">Go to login</Link>
        </Button>
      </AuthCard>
    )
  } else if (!token || (reset.error instanceof ApiException && reset.error.httpStatus === 404)) {
    content = (
      <AuthCard
        title="This reset link is invalid or expired"
        subtitle="A link works once, and only the newest one you asked for."
      >
        <Button asChild size="lg" className="w-full">
          <Link to="/forgot-password">Request a new link</Link>
        </Button>
      </AuthCard>
    )
  } else {
    content = (
      <AuthCard
        title="Set a new password"
        subtitle="You will be logged out everywhere else."
        alert={errors.general && <FormAlert title={errors.general} />}
      >
        <form noValidate className="space-y-4" onSubmit={handleSubmit}>
          <FormField
            label="New password"
            name="password"
            type="password"
            autoComplete="new-password"
            hint="At least 8 characters"
            value={password}
            onValueChange={setPassword}
            error={errors.fields.password}
          />
          <SubmitButton pending={reset.isPending} pendingLabel="Saving…">
            Set password
          </SubmitButton>
        </form>
      </AuthCard>
    )
  }

  return <div className="theme-public">{isFetched ? <AuthLayout>{content}</AuthLayout> : <LoadingScreen />}</div>
}
