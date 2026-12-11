import { useSearchParams } from 'react-router'
import { usePageParam } from '@/lib/pageParam'
import {
  type SortDirection,
  TASK_PRIORITIES,
  TASK_SORT_KEYS,
  TASK_STATUSES,
  type TaskFilters,
  type TaskPriority,
  type TaskSortKey,
  type TaskStatus,
} from './tasksApi'

const positiveInteger = (value: string | null) => (value && /^[1-9]\d{0,17}$/.test(value) ? Number(value) : null)
const oneOf = <T extends string>(allowed: readonly T[], value: string | null) =>
  allowed.find((candidate) => candidate === value) ?? null

/** The direction a column is sorted in when it is chosen first. */
const firstDirection: Record<TaskSortKey, SortDirection> = { createdOn: 'desc', dueDate: 'asc', priority: 'desc' }

type Change = Partial<{
  search: string
  status: TaskStatus | null
  priority: TaskPriority | null
  assigneeId: number | null
  teamId: number | null
  goalId: number | null
  overdue: boolean
}>

const paramOf: Record<keyof Change, string> = {
  search: 'q',
  status: 'status',
  priority: 'priority',
  assigneeId: 'assignee',
  teamId: 'team',
  goalId: 'goal',
  overdue: 'overdue',
}

/**
 * The filters, the sorting and the page of a task list, kept in the address so that they survive a
 * refresh. Other parameters, such as the tab, are left alone.
 */
export function useTaskListParams() {
  const [searchParams, setSearchParams] = useSearchParams()
  const { page, goToPage, useLastPageFallback } = usePageParam()

  const sort = oneOf(TASK_SORT_KEYS, searchParams.get('sort')) ?? 'createdOn'
  const dir = oneOf(['asc', 'desc'] as const, searchParams.get('dir'))
  const filters: TaskFilters = {
    search: searchParams.get('q') ?? '',
    status: oneOf(TASK_STATUSES, searchParams.get('status')),
    priority: oneOf(TASK_PRIORITIES, searchParams.get('priority')),
    assigneeId: positiveInteger(searchParams.get('assignee')),
    teamId: positiveInteger(searchParams.get('team')),
    goalId: positiveInteger(searchParams.get('goal')),
    overdue: searchParams.get('overdue') === 'true',
    sort,
    direction: dir ?? firstDirection[sort],
  }

  function setFilters(change: Change) {
    setSearchParams(
      (current) => {
        const params = new URLSearchParams(current)
        for (const key of Object.keys(change) as (keyof Change)[]) {
          const value = change[key]
          const name = paramOf[key]
          if (value === null || value === undefined || value === '' || value === false) params.delete(name)
          else params.set(name, String(value))
        }
        // The page of the old result means nothing for the new one.
        params.delete('page')
        return params
      },
      { replace: true },
    )
  }

  /** Sorts by the column, or reverses the order when it already is. */
  function toggleSort(key: string) {
    const next = oneOf(TASK_SORT_KEYS, key)
    if (!next) return
    const direction = key === filters.sort ? (filters.direction === 'asc' ? 'desc' : 'asc') : firstDirection[next]
    setSearchParams(
      (current) => {
        const params = new URLSearchParams(current)
        params.set('sort', next)
        params.set('dir', direction)
        params.delete('page')
        return params
      },
      { replace: true },
    )
  }

  const hasFilters =
    filters.search.trim() !== '' ||
    filters.status !== null ||
    filters.priority !== null ||
    filters.assigneeId !== null ||
    filters.teamId !== null ||
    filters.goalId !== null ||
    filters.overdue

  function clearFilters() {
    setFilters({ search: '', status: null, priority: null, assigneeId: null, teamId: null, goalId: null, overdue: false })
  }

  return { filters, page, goToPage, useLastPageFallback, setFilters, toggleSort, hasFilters, clearFilters }
}

/** The goal that the board is limited to, kept in the address. The board takes no other filter. */
export function useBoardGoalParam() {
  const [searchParams, setSearchParams] = useSearchParams()
  const goalId = positiveInteger(searchParams.get('goal'))

  function setGoalId(next: number | null) {
    setSearchParams(
      (current) => {
        const params = new URLSearchParams(current)
        if (next === null) params.delete('goal')
        else params.set('goal', String(next))
        return params
      },
      { replace: true },
    )
  }

  return { goalId, setGoalId }
}
