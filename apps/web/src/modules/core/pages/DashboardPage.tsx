import { ArrowRight, Layers, LogOut, Mail, Plus, UserPlus } from 'lucide-react'
import { Link } from 'react-router'
import { EmptyState } from '@/components/EmptyState'
import { PageHeader } from '@/components/PageHeader'
import { StatusBadge } from '@/components/StatusBadge'
import { Button } from '@/components/ui/button'
import { useCurrentUser, useLogout } from '../auth'

export function DashboardPage() {
  const { data } = useCurrentUser()
  const logout = useLogout()
  if (!data) return null

  if (!data.organization) {
    return (
      <div className="space-y-page-md">
        <PageHeader title="Dashboard" />
        <EmptyState
          icon={Mail}
          title="You are not part of an organization yet."
          description="Open your invite link to join one."
          note={logout.isError ? 'You could not be logged out. Please try again.' : undefined}
        >
          <Button size="lg" variant="outline" disabled={logout.isPending} onClick={() => logout.mutate()}>
            <LogOut aria-hidden />
            Log out
          </Button>
        </EmptyState>
      </div>
    )
  }

  return (
    <div className="space-y-page-md">
      <PageHeader title="Dashboard" />

      <section className="flex flex-wrap items-center gap-3 rounded-lg bg-card p-5 shadow-card">
        <h2 className="text-headline-md wrap-anywhere">Welcome, {data.user.name}</h2>
        <StatusBadge dot>{data.organization.name}</StatusBadge>
      </section>

      {/* An organization cannot have any content yet, so the empty state is always shown. */}
      <EmptyState
        icon={Layers}
        title="Create your first product"
        description="Get started by defining a product. You'll be able to organize teams and track their work in one place."
        note="Creating products from here is not available yet."
      >
        <Button size="lg" disabled>
          <Plus aria-hidden />
          Create product
          <ArrowRight aria-hidden />
        </Button>
        {data.role === 'ADMIN' && (
          <Button asChild size="lg" variant="secondary">
            <Link to="/members">
              <UserPlus aria-hidden />
              Invite team members
            </Link>
          </Button>
        )}
      </EmptyState>
    </div>
  )
}
