import { Flag } from 'lucide-react'
import { EmptyState } from '@/components/EmptyState'
import { LoadError } from '@/components/LoadError'
import { PageHeader } from '@/components/PageHeader'
import { usePageParam } from '@/lib/pageParam'
import { GoalGrid, GoalGridSkeleton } from '../components/GoalGrid'
import { useMyGoals, useProductNames } from '../goalQueries'

/** The active goals that the logged-in user owns, in every product. */
export function MyGoalsPage() {
  const { page, goToPage, useLastPageFallback } = usePageParam()
  const goals = useMyGoals(page)
  const productNames = useProductNames()
  const isPastEnd = useLastPageFallback(goals.data?.metadata)

  let content
  if (goals.isError && !goals.data) {
    content = <LoadError title="Your goals could not be loaded" error={goals.error} onRetry={() => void goals.refetch()} />
  } else if (!goals.data || isPastEnd) {
    content = <GoalGridSkeleton />
  } else if (goals.data.metadata.totalItems === 0) {
    content = (
      <EmptyState
        icon={Flag}
        title="No goals yet"
        description="Active goals that you own appear here."
      />
    )
  } else {
    content = (
      <GoalGrid
        goals={goals.data.items}
        metadata={goals.data.metadata}
        onPageChange={goToPage}
        productName={(goal) => productNames.data?.get(goal.productId)}
      />
    )
  }

  const total = goals.data?.metadata.totalItems
  return (
    <div className="space-y-4">
      <PageHeader
        title="My goals"
        description={total === undefined ? undefined : `${total} active ${total === 1 ? 'goal' : 'goals'} owned by you`}
      />
      {content}
    </div>
  )
}
