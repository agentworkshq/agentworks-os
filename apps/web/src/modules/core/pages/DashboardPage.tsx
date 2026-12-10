import { AlarmClock, ArrowRight, CircleCheckBig, Layers, ListTodo, LogOut, Mail, Network, Plus, UserPlus, Users } from 'lucide-react'
import { Link } from 'react-router'
import { EmptyState } from '@/components/EmptyState'
import { PageHeader } from '@/components/PageHeader'
import { StatusBadge } from '@/components/StatusBadge'
import { Button } from '@/components/ui/button'
import { useDashboardSummary, useProductTree } from '@/modules/projects/queries'
import { useCurrentUser, useLogout } from '../auth'
import {
  ProductTreePanel,
  RecentActivityPanel,
  RecentInvitesPanel,
  SummaryCard,
} from '../components/DashboardPanels'
import { useRecentActivity, useRecentInvites } from '../queries'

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
    <OrganizationDashboard
      userName={data.user.name}
      organizationName={data.organization.name}
      isAdmin={data.role === 'ADMIN'}
    />
  )
}

type OrganizationDashboardProps = {
  userName: string
  organizationName: string
  isAdmin: boolean
}

function OrganizationDashboard({ userName, organizationName, isAdmin }: OrganizationDashboardProps) {
  const summary = useDashboardSummary()
  const tree = useProductTree()
  const invites = useRecentInvites(isAdmin)
  const activity = useRecentActivity(isAdmin)

  const hasNoProducts = summary.data?.products === 0

  const adminPanels = (
    <>
      <RecentInvitesPanel
        invites={invites.data?.items}
        state={{ isPending: invites.isPending, isError: invites.isError, retry: () => void invites.refetch() }}
      />
      <RecentActivityPanel
        entries={activity.data?.items}
        state={{ isPending: activity.isPending, isError: activity.isError, retry: () => void activity.refetch() }}
      />
    </>
  )

  return (
    <div className="space-y-page-md">
      <PageHeader title="Dashboard" />

      <section className="flex flex-wrap items-center gap-3 rounded-lg bg-card p-5 shadow-card">
        <h2 className="text-headline-md wrap-anywhere">Welcome, {userName}</h2>
        <StatusBadge dot>{organizationName}</StatusBadge>
      </section>

      <div className="grid grid-cols-1 gap-gutter sm:grid-cols-2 xl:grid-cols-4">
        <SummaryCard label="Products" icon={Layers} to="/products" value={summary.data?.products} />
        <SummaryCard label="Teams" icon={Network} to="/products" value={summary.data?.teams} />
        <SummaryCard label="Members" icon={Users} to="/members" value={summary.data?.activeMembers} />
        <SummaryCard
          label="Pending invites"
          icon={Mail}
          to={isAdmin ? '/members?tab=invites' : '/members'}
          value={summary.data?.pendingInvites}
        />
      </div>

      <div className="grid grid-cols-1 gap-gutter sm:grid-cols-3">
        <SummaryCard label="Open tasks" icon={ListTodo} to="/products" value={summary.data?.openTasks} />
        <SummaryCard label="Overdue" icon={AlarmClock} to="/products" value={summary.data?.overdueTasks} />
        <SummaryCard label="My open tasks" icon={CircleCheckBig} to="/tasks/mine" value={summary.data?.myOpenTasks} />
      </div>

      {hasNoProducts && (
        <EmptyState
          icon={Layers}
          title="Create your first product"
          description="Get started by defining a product. You'll be able to organize teams and track their work in one place."
        >
          {isAdmin && (
            <Button asChild size="lg">
              <Link to="/products">
                <Plus aria-hidden />
                Create product
                <ArrowRight aria-hidden />
              </Link>
            </Button>
          )}
          {isAdmin && (
            <Button asChild size="lg" variant="secondary">
              <Link to="/members">
                <UserPlus aria-hidden />
                Invite team members
              </Link>
            </Button>
          )}
        </EmptyState>
      )}

      {hasNoProducts ? (
        isAdmin && <div className="grid grid-cols-1 gap-gutter-lg lg:grid-cols-2">{adminPanels}</div>
      ) : (
        <div className="grid grid-cols-1 items-start gap-gutter-lg lg:grid-cols-2">
          <ProductTreePanel
            items={tree.data?.items}
            total={tree.data?.metadata.totalItems}
            state={{ isPending: tree.isPending, isError: tree.isError, retry: () => void tree.refetch() }}
          />
          {isAdmin && <div className="space-y-gutter-lg">{adminPanels}</div>}
        </div>
      )}
    </div>
  )
}
