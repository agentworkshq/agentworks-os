import { useSearchParams } from 'react-router'
import { usePageParam } from '@/lib/pageParam'
import { GOAL_STATUSES, type GoalFilters, type GoalStatus } from './goalsApi'

const ALL_STATUSES = 'all'

/** The Goals tab starts with the active goals. */
const DEFAULT_STATUS: GoalStatus = 'ACTIVE'

const positiveInteger = (value: string | null) => (value && /^[1-9]\d{0,17}$/.test(value) ? Number(value) : null)

/** The status and owner filters and the page of the Goals tab, kept in the address. */
export function useGoalListParams() {
  const [searchParams, setSearchParams] = useSearchParams()
  const { page, goToPage, useLastPageFallback } = usePageParam()

  const rawStatus = searchParams.get('goalStatus')
  const filters: GoalFilters = {
    status:
      rawStatus === ALL_STATUSES ? null : (GOAL_STATUSES.find((status) => status === rawStatus) ?? DEFAULT_STATUS),
    ownerId: positiveInteger(searchParams.get('owner')),
  }

  function setFilters(change: Partial<GoalFilters>) {
    setSearchParams(
      (current) => {
        const params = new URLSearchParams(current)
        if ('status' in change) {
          // The default is kept out of the address, "all" has to be spelled out.
          if (change.status === DEFAULT_STATUS) params.delete('goalStatus')
          else params.set('goalStatus', change.status ?? ALL_STATUSES)
        }
        if ('ownerId' in change) {
          if (change.ownerId === null || change.ownerId === undefined) params.delete('owner')
          else params.set('owner', String(change.ownerId))
        }
        // The page of the old result means nothing for the new one.
        params.delete('page')
        return params
      },
      { replace: true },
    )
  }

  const hasFilters = filters.status !== DEFAULT_STATUS || filters.ownerId !== null
  const clearFilters = () => setFilters({ status: DEFAULT_STATUS, ownerId: null })

  return { filters, page, goToPage, useLastPageFallback, setFilters, hasFilters, clearFilters }
}
