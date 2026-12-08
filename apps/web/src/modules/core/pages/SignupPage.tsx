import { type FormEvent, useState } from 'react'
import { Link } from 'react-router'
import { AuthCard } from '@/components/AuthCard'
import { AuthLayout } from '@/components/AuthLayout'
import { FormAlert } from '@/components/FormAlert'
import { FormField } from '@/components/FormField'
import { LoadingScreen } from '@/components/LoadingScreen'
import { StatusBadge } from '@/components/StatusBadge'
import { SubmitButton } from '@/components/SubmitButton'
import { Button } from '@/components/ui/button'
import { toFormErrors } from '@/lib/formErrors'
import { usePublicConfig, useSignup } from '../auth'

const labels = {
  name: 'Name',
  email: 'Email',
  password: 'Password',
  orgName: 'Organization name',
}

export function SignupPage() {
  const config = usePublicConfig()

  if (config.isPending) return <LoadingScreen />
  // Without an answer the form is shown: the API refuses a signup that is not allowed.
  if (config.data?.signupEnabled === false) return <SignupDisabled />
  return <SignupForm />
}

function SignupDisabled() {
  return (
    <AuthLayout>
      <AuthCard title="Signup is disabled" subtitle="Signup is disabled on this server. Ask an admin for an invite.">
        <Button asChild size="lg" className="w-full">
          <Link to="/login">Go to login</Link>
        </Button>
      </AuthCard>
    </AuthLayout>
  )
}

function SignupForm() {
  const [values, setValues] = useState({ name: '', email: '', password: '', orgName: '' })
  const signup = useSignup()
  const errors = toFormErrors(signup.error, labels)

  const setValue = (field: keyof typeof values) => (value: string) =>
    setValues((current) => ({ ...current, [field]: value }))

  function handleSubmit(event: FormEvent) {
    event.preventDefault()
    signup.mutate(values)
  }

  return (
    <AuthLayout badge={<StatusBadge tone="active">B2B Project OS</StatusBadge>}>
      <AuthCard
        title="Create your workspace"
        subtitle="Set up your organization in a minute."
        alert={errors.general && <FormAlert title={errors.general} />}
        footer={
          <>
            Already have an account?{' '}
            <Link to="/login" className="font-semibold text-link hover:underline">
              Log in
            </Link>
          </>
        }
        separatedFooter
      >
        <form noValidate className="space-y-4" onSubmit={handleSubmit}>
          <FormField
            label="Your name"
            name="name"
            autoComplete="name"
            value={values.name}
            onValueChange={setValue('name')}
            error={errors.fields.name}
          />
          <FormField
            label="Work email"
            name="email"
            type="email"
            autoComplete="email"
            placeholder="you@company.com"
            value={values.email}
            onValueChange={setValue('email')}
            error={errors.fields.email}
          />
          <FormField
            label="Password"
            name="password"
            type="password"
            autoComplete="new-password"
            hint="At least 8 characters"
            value={values.password}
            onValueChange={setValue('password')}
            error={errors.fields.password}
          />
          <FormField
            label="Organization name"
            name="orgName"
            autoComplete="organization"
            value={values.orgName}
            onValueChange={setValue('orgName')}
            error={errors.fields.orgName}
          />
          <SubmitButton pending={signup.isPending} pendingLabel="Creating workspace…">
            Create workspace
          </SubmitButton>
        </form>
      </AuthCard>
    </AuthLayout>
  )
}
