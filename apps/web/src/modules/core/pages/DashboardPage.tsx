import { ArrowRight, Layers, Plus, UserPlus } from 'lucide-react'
import { EmptyState } from '@/components/EmptyState'
import { PageHeader } from '@/components/PageHeader'
import { StatusBadge } from '@/components/StatusBadge'
import { Button } from '@/components/ui/button'
import { useCurrentUser } from '../auth'

export function DashboardPage() {
  const { data } = useCurrentUser()
  if (!data) return null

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
        note="Creating products and inviting members is not available yet."
      >
        <Button size="lg" disabled>
          <Plus aria-hidden />
          Create product
          <ArrowRight aria-hidden />
        </Button>
        <Button size="lg" variant="secondary" disabled>
          <UserPlus aria-hidden />
          Invite team members
        </Button>
      </EmptyState>
    </div>
  )
}
