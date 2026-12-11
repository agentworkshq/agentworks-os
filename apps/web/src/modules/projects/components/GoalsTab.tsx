import { Flag, Plus, SearchX } from 'lucide-react'
import { useState } from 'react'
import { EmptyState } from '@/components/EmptyState'
import { LoadError } from '@/components/LoadError'
import { Button } from '@/components/ui/button'
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select'
import { goalStatusLabels } from '../goalLabels'
import { useGoalListParams } from '../goalParams'
import { useProductGoals } from '../goalQueries'
import { GOAL_STATUSES, type GoalStatus } from '../goalsApi'
import { usePermissions } from '../permissions'
import { useTaskMembers } from '../taskQueries'
import { GoalDialog } from './GoalDialog'
import { GoalGrid, GoalGridSkeleton } from './GoalGrid'

const ALL = 'all'

export function GoalsTab({ productId }: { productId: number }) {
  const { filters, page, goToPage, useLastPageFallback, setFilters, hasFilters, clearFilters } = useGoalListParams()
  const goals = useProductGoals(productId, filters, page)
  const members = useTaskMembers()
  const { canManageGoals } = usePermissions()
  const [creating, setCreating] = useState(false)
  const isPastEnd = useLastPageFallback(goals.data?.metadata)

  const newGoalButton = canManageGoals && (
    <Button size="lg" onClick={() => setCreating(true)}>
      <Plus aria-hidden />
      New goal
    </Button>
  )

  let content
  if (goals.isError && !goals.data) {
    content = <LoadError title="Goals could not be loaded" error={goals.error} onRetry={() => void goals.refetch()} />
  } else if (!goals.data || isPastEnd) {
    content = <GoalGridSkeleton />
  } else if (goals.data.metadata.totalItems === 0) {
    content = hasFilters ? (
      <EmptyState icon={SearchX} title="No goals match your filters" description="Try other filters.">
        <Button variant="outline" onClick={clearFilters}>
          Clear filters
        </Button>
      </EmptyState>
    ) : (
      <EmptyState
        icon={Flag}
        title="No goals yet"
        description={
          canManageGoals
            ? 'Create a goal and link tasks to it to follow how far the product has come.'
            : 'Goals appear here once an administrator or a lead creates them.'
        }
      >
        {newGoalButton}
      </EmptyState>
    )
  } else {
    content = <GoalGrid goals={goals.data.items} metadata={goals.data.metadata} onPageChange={goToPage} />
  }

  return (
    <section aria-label="Goals" className="space-y-4">
      <div className="flex flex-wrap items-center gap-3">
        <Select
          value={filters.status ?? ALL}
          onValueChange={(value) => setFilters({ status: value === ALL ? null : (value as GoalStatus) })}
        >
          <SelectTrigger aria-label="Filter by status" className="min-w-40">
            <SelectValue />
          </SelectTrigger>
          <SelectContent position="popper">
            <SelectItem value={ALL}>All statuses</SelectItem>
            {GOAL_STATUSES.map((status) => (
              <SelectItem key={status} value={status}>
                {goalStatusLabels[status]}
              </SelectItem>
            ))}
          </SelectContent>
        </Select>
        <Select
          value={filters.ownerId === null ? ALL : String(filters.ownerId)}
          onValueChange={(value) => setFilters({ ownerId: value === ALL ? null : Number(value) })}
        >
          <SelectTrigger aria-label="Filter by owner" className="min-w-40">
            <SelectValue />
          </SelectTrigger>
          <SelectContent position="popper">
            <SelectItem value={ALL}>All owners</SelectItem>
            {/* An owner in the address that the list of members lacks stays visible. */}
            {filters.ownerId !== null && !members.data?.some((member) => member.id === filters.ownerId) && (
              <SelectItem value={String(filters.ownerId)}>Selected owner</SelectItem>
            )}
            {(members.data ?? []).map((member) => (
              <SelectItem key={member.id} value={String(member.id)}>
                {member.active ? member.name : `${member.name} (inactive)`}
              </SelectItem>
            ))}
          </SelectContent>
        </Select>
        {goals.data && goals.data.metadata.totalItems > 0 && <div className="ml-auto">{newGoalButton}</div>}
      </div>
      {content}
      {creating && <GoalDialog productId={productId} onClose={() => setCreating(false)} />}
    </section>
  )
}
