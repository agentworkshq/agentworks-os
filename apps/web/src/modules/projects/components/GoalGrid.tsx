import type { Goal } from '../goalsApi'
import type { PageMetadata } from '@/lib/types'
import { Pagination } from '@/components/Pagination'
import { Skeleton } from '@/components/ui/skeleton'
import { GoalCard } from './GoalCard'

type GoalGridProps = {
  goals: Goal[]
  metadata: PageMetadata
  onPageChange: (page: number) => void
  /** Names the product of a goal, for lists that mix several products. */
  /** Shows the name of each goal's product, for lists that span products. */
  showProductName?: boolean
}

/** The cards of one page of goals, with the range that is shown and the page controls. */
export function GoalGrid({ goals, metadata, onPageChange, showProductName }: GoalGridProps) {
  const first = metadata.currentPage * metadata.pageSize + 1
  const last = first + goals.length - 1

  return (
    <div className="space-y-4">
      <ul className="grid gap-4 sm:grid-cols-2 xl:grid-cols-3">
        {goals.map((goal) => (
          <GoalCard key={goal.id} goal={goal} productName={showProductName ? goal.productName : undefined} />
        ))}
      </ul>
      <div className="flex flex-wrap items-center justify-between gap-3">
        <p className="text-body-sm text-muted-foreground">
          Showing {first} to {last} of {metadata.totalItems} {metadata.totalItems === 1 ? 'goal' : 'goals'}
        </p>
        <Pagination metadata={metadata} onPageChange={onPageChange} />
      </div>
    </div>
  )
}

export function GoalGridSkeleton() {
  return (
    <div role="status" className="grid gap-4 sm:grid-cols-2 xl:grid-cols-3">
      <span className="sr-only">Loading goals…</span>
      {[0, 1, 2].map((placeholder) => (
        <Skeleton key={placeholder} className="h-40 w-full" />
      ))}
    </div>
  )
}
