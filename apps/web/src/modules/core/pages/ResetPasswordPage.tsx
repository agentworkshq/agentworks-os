import { type FormEvent, useEffect, useState } from 'react'
import { Link, useSearchParams } from 'react-router'
import { toast } from 'sonner'
import { AuthCard } from '@/components/AuthCard'
import { AuthLayout } from '@/components/AuthLayout'
import { FormAlert } from '@/components/FormAlert'
import { FormField } from '@/components/FormField'
import { SubmitButton } from '@/components/SubmitButton'
import { Button } from '@/components/ui/button'
import { ApiException } from '@/lib/api'
import { toFormErrors } from '@/lib/formErrors'
import { toastError } from '@/lib/notify'
import { useResetPassword } from '../auth'

const labels = { password: 'Password' }

const INVALID_LINK = 'E034'

const isInvalidLink = (error: Error | null) => error instanceof ApiException && error.errorCode === INVALID_LINK

type Mismatches = { password?: string; confirmation?: string }

/** Where a password reset link leads. */
export function ResetPasswordPage() {
  const [searchParams, setSearchParams] = useSearchParams()
  // Kept in memory only, and taken out of the address bar and the history entry.
  const [token] = useState(() => searchParams.get('token') ?? '')
  const [values, setValues] = useState({ password: '', confirmation: '' })
  const [problems, setProblems] = useState<Mismatches>({})
  const reset = useResetPassword()
  const errors = toFormErrors(reset.error, labels)

  useEffect(() => {
    if (searchParams.has('token')) setSearchParams({}, { replace: true })
  }, [searchParams, setSearchParams])

  const setValue = (field: keyof typeof values) => (value: string) =>
    setValues((current) => ({ ...current, [field]: value }))

  function handleSubmit(event: FormEvent) {
    event.preventDefault()
    const found: Mismatches = {}
    if (values.password.length < 8) found.password = 'Password must be at least 8 characters.'
    if (values.confirmation !== values.password) found.confirmation = 'The passwords do not match.'
    setProblems(found)
    if (found.password || found.confirmation) return

    reset.mutate(
      { token, password: values.password },
      {
        onSuccess: () => toast.success('Your password was changed.'),
        onError: (error) => {
          // Field errors and a dead link are shown on the page.
          if (!isInvalidLink(error) && !(error instanceof ApiException && error.errors.length > 0)) {
            toastError(error, 'reset-password')
          }
        },
      },
    )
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
  } else if (!token || isInvalidLink(reset.error)) {
    content = (
      <AuthCard
        title="This reset link is invalid or expired"
        subtitle="Open the newest link from your email, or request another one."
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
            value={values.password}
            onValueChange={setValue('password')}
            error={problems.password ?? errors.fields.password}
          />
          <FormField
            label="Confirm password"
            name="confirmation"
            type="password"
            autoComplete="new-password"
            value={values.confirmation}
            onValueChange={setValue('confirmation')}
            error={problems.confirmation}
          />
          <SubmitButton pending={reset.isPending} pendingLabel="Saving…">
            Set password
          </SubmitButton>
        </form>
      </AuthCard>
    )
  }

  return <AuthLayout>{content}</AuthLayout>
}
