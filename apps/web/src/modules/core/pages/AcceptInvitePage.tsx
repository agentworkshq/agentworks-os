import { ArrowRight, LoaderCircle, TriangleAlert } from 'lucide-react'
import { type FormEvent, type ReactNode, useState } from 'react'
import { Link, useSearchParams } from 'react-router'
import { AuthCard } from '@/components/AuthCard'
import { AuthLayout } from '@/components/AuthLayout'
import { FormAlert } from '@/components/FormAlert'
import { FormField } from '@/components/FormField'
import { SubmitButton } from '@/components/SubmitButton'
import { Button } from '@/components/ui/button'
import { Skeleton } from '@/components/ui/skeleton'
import { ApiException } from '@/lib/api'
import { toFormErrors } from '@/lib/formErrors'
import { useCurrentUser, useLogout } from '../auth'
import type { InviteInfo } from '../invitesApi'
import { useAcceptInvite, useInviteInfo } from '../queries'
import { roleLabels } from '../roles'

const labels = { name: 'Name', password: 'Password' }

const hasStatus = (error: unknown, status: number) => error instanceof ApiException && error.httpStatus === status

/** Where an invite link leads. What it offers depends on who the invite is for and who is looking. */
export function AcceptInvitePage() {
  const [searchParams] = useSearchParams()
  const token = searchParams.get('token') ?? ''
  const info = useInviteInfo(token)
  const currentUser = useCurrentUser()
  const accept = useAcceptInvite()

  let content: ReactNode
  if (!token || hasStatus(info.error, 404) || hasStatus(accept.error, 404)) {
    content = <InvalidInvite />
  } else if (info.data && currentUser.data !== undefined) {
    const variant = { token, invite: info.data, accept }
    content = info.data.userExists ? <ExistingAccount {...variant} /> : <NewAccount {...variant} />
  } else if (info.isError || currentUser.isError) {
    content = (
      <AuthCard title="This invite could not be loaded" subtitle={(info.error ?? currentUser.error)?.message}>
        <Button
          size="lg"
          variant="outline"
          className="w-full"
          disabled={info.isFetching || currentUser.isFetching}
          onClick={() => {
            if (info.isError) void info.refetch()
            if (currentUser.isError) void currentUser.refetch()
          }}
        >
          Try again
        </Button>
      </AuthCard>
    )
  } else {
    content = <LoadingCard />
  }

  return (
    <div className="theme-public">
      <AuthLayout>{content}</AuthLayout>
    </div>
  )
}

function LoadingCard() {
  return (
    <div role="status" className="w-full space-y-4 rounded-lg border bg-card p-6 shadow-card sm:p-9">
      <span className="sr-only">Loading…</span>
      <Skeleton className="mx-auto h-8 w-3/4" />
      <Skeleton className="mx-auto h-5 w-1/2" />
      <Skeleton className="h-10 w-full" />
      <Skeleton className="h-10 w-full" />
    </div>
  )
}

function InvalidInvite() {
  return (
    <AuthCard
      icon={
        <span className="flex size-12 items-center justify-center rounded-full bg-destructive-surface text-destructive-surface-foreground">
          <TriangleAlert aria-hidden className="size-6" />
        </span>
      }
      title="This invite link is invalid or expired"
      subtitle="Please ask your workspace administrator to send you a new invitation."
    >
      <div className="text-center">
        <Button asChild variant="link">
          <Link to="/login">
            Go to login
            <ArrowRight aria-hidden />
          </Link>
        </Button>
      </div>
    </AuthCard>
  )
}

type VariantProps = {
  token: string
  invite: InviteInfo
  accept: ReturnType<typeof useAcceptInvite>
}

function InviteCard({ invite, alert, children }: { invite: InviteInfo; alert: ReactNode; children: ReactNode }) {
  return (
    <AuthCard
      title={`You’ve been invited to join ${invite.orgName}`}
      subtitle={
        <>
          as <strong className="font-semibold text-foreground">{roleLabels[invite.role]}</strong>, for{' '}
          <strong className="font-semibold text-foreground">{invite.email}</strong>
        </>
      }
      alert={alert}
    >
      {children}
    </AuthCard>
  )
}

/** Someone new picks a name and a password, which creates the account and logs them in. */
function NewAccount({ token, invite, accept }: VariantProps) {
  const [values, setValues] = useState({ name: '', password: '' })
  const errors = toFormErrors(accept.error, labels)

  const setValue = (field: keyof typeof values) => (value: string) =>
    setValues((current) => ({ ...current, [field]: value }))

  function handleSubmit(event: FormEvent) {
    event.preventDefault()
    accept.mutate({ token, ...values })
  }

  return (
    <InviteCard invite={invite} alert={errors.general && <FormAlert title={errors.general} />}>
      <form noValidate className="space-y-4" onSubmit={handleSubmit}>
        <FormField
          label="Your name"
          name="name"
          autoComplete="name"
          placeholder="Your full name"
          value={values.name}
          onValueChange={setValue('name')}
          error={errors.fields.name}
        />
        <FormField
          label="Password"
          name="password"
          type="password"
          autoComplete="new-password"
          placeholder="Create a strong password"
          hint="At least 8 characters"
          value={values.password}
          onValueChange={setValue('password')}
          error={errors.fields.password}
        />
        <SubmitButton pending={accept.isPending} pendingLabel="Joining…">
          Accept invite and join
        </SubmitButton>
      </form>
    </InviteCard>
  )
}

/** The invited address has an account, which has to be the logged-in one to accept. */
function ExistingAccount({ token, invite, accept }: VariantProps) {
  const { data: current } = useCurrentUser()
  const logout = useLogout()
  const returnPath = `/invite/accept?token=${encodeURIComponent(token)}`

  let alert: ReactNode
  if (hasStatus(accept.error, 403)) {
    alert = <FormAlert title={`Log in with ${invite.email} to accept this invite.`} />
  } else if (accept.error) {
    alert = <FormAlert title={accept.error.message} />
  } else if (logout.isError) {
    alert = <FormAlert title="You could not be logged out. Please try again." />
  }

  let action: ReactNode
  if (!current) {
    action = (
      <Button asChild size="lg" className="w-full">
        <Link to={`/login?redirect=${encodeURIComponent(returnPath)}`}>
          Log in to accept
          <ArrowRight aria-hidden />
        </Link>
      </Button>
    )
  } else if (current.user.email.toLowerCase() === invite.email.toLowerCase()) {
    action = (
      <Button size="lg" className="w-full" disabled={accept.isPending} onClick={() => accept.mutate({ token })}>
        {accept.isPending && <LoaderCircle aria-hidden className="animate-spin" />}
        Accept invite
      </Button>
    )
  } else {
    action = (
      <div className="space-y-4 text-center">
        <p className="text-body-md wrap-anywhere">
          This invite is for <strong className="font-semibold">{invite.email}</strong>, but you are logged in as{' '}
          {current.user.email}.
        </p>
        <Button
          size="lg"
          variant="outline"
          className="w-full"
          disabled={logout.isPending}
          onClick={() => {
            accept.reset()
            logout.mutate()
          }}
        >
          Log out
        </Button>
      </div>
    )
  }

  return (
    <InviteCard invite={invite} alert={alert}>
      <div className="space-y-4">
        {invite.hasActiveOrganization && (
          <p className="rounded-lg bg-highlight p-3.5 text-body-sm text-foreground">
            This account already belongs to an organization, so accepting this invite will fail.
          </p>
        )}
        {action}
      </div>
    </InviteCard>
  )
}
