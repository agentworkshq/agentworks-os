import { type FormEvent, useState } from 'react'
import { Link } from 'react-router'
import { AuthCard } from '@/components/AuthCard'
import { AuthLayout } from '@/components/AuthLayout'
import { FormAlert } from '@/components/FormAlert'
import { FormField } from '@/components/FormField'
import { SubmitButton } from '@/components/SubmitButton'
import { ApiException } from '@/lib/api'
import { toFormErrors } from '@/lib/formErrors'
import { useLogin, usePublicConfig } from '../auth'

const labels = { email: 'Email', password: 'Password' }

export function LoginPage() {
  const [values, setValues] = useState({ email: '', password: '' })
  const login = useLogin()
  const config = usePublicConfig()
  // Waits for the answer, so that the link does not appear and then vanish.
  const offersSignup = !config.isPending && config.data?.signupEnabled !== false
  const errors = toFormErrors(login.error, labels)
  const isRejected = login.error instanceof ApiException && login.error.httpStatus === 401

  const setValue = (field: keyof typeof values) => (value: string) =>
    setValues((current) => ({ ...current, [field]: value }))

  function handleSubmit(event: FormEvent) {
    event.preventDefault()
    login.mutate(values)
  }

  return (
    <AuthLayout>
      <AuthCard
        title="Welcome back"
        subtitle="Enter your credentials to access your account."
        alert={
          errors.general && (
            <FormAlert
              title={errors.general}
              description={isRejected ? 'Please check your email and password and try again.' : undefined}
            />
          )
        }
        footer={
          offersSignup && (
            <>
              New here?{' '}
              <Link to="/signup" className="font-semibold text-link hover:underline">
                Create a workspace
              </Link>
            </>
          )
        }
      >
        <form noValidate className="space-y-4" onSubmit={handleSubmit}>
          <FormField
            label="Work email"
            name="email"
            type="email"
            autoComplete="email"
            placeholder="you@company.com"
            value={values.email}
            onValueChange={setValue('email')}
            error={errors.fields.email}
            invalid={isRejected}
          />
          <FormField
            label="Password"
            name="password"
            type="password"
            autoComplete="current-password"
            action={
              <Link to="/forgot-password" className="text-label-sm font-semibold text-link hover:underline">
                Forgot password?
              </Link>
            }
            value={values.password}
            onValueChange={setValue('password')}
            error={errors.fields.password}
            invalid={isRejected}
          />
          <SubmitButton pending={login.isPending} pendingLabel="Logging in…">
            Log in
          </SubmitButton>
        </form>
      </AuthCard>
    </AuthLayout>
  )
}
