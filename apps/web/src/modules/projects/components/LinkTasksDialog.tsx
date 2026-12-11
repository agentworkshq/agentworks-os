import { LoaderCircle } from 'lucide-react'
import { useId, useState } from 'react'
import { LoadError } from '@/components/LoadError'
import { Pagination } from '@/components/Pagination'
import { Button } from '@/components/ui/button'
import { Dialog, DialogContent, DialogDescription, DialogHeader, DialogTitle } from '@/components/ui/dialog'
import { Skeleton } from '@/components/ui/skeleton'
import { cn } from '@/lib/utils'
import { useLinkTasks } from '../goalQueries'
import { type Goal, LINK_TASKS_LIMIT } from '../goalsApi'
import { useTaskPermissions } from '../permissions'
import { useProductTasks } from '../taskQueries'
import type { Task, TaskFilters } from '../tasksApi'
import { GoalChip } from './GoalChip'
import { SearchBox } from './TaskFilterBar'
import { TaskStatusBadge } from './TaskBadges'

type LinkTasksDialogProps = {
  goal: Goal
  onClose: () => void
}

const baseFilters: TaskFilters = {
  search: '',
  status: null,
  priority: null,
  assigneeId: null,
  teamId: null,
  goalId: null,
  overdue: false,
  sort: 'createdOn',
  direction: 'desc',
}

/**
 * Picks tasks of the goal's product and links them, at most {@link LINK_TASKS_LIMIT} at a time. The tasks
 * are saved one after the other, because the API links one task per request.
 */
export function LinkTasksDialog({ goal, onClose }: LinkTasksDialogProps) {
  const [search, setSearch] = useState('')
  const [page, setPage] = useState(0)
  // Kept across pages and searches, so that a choice is not lost when the list changes.
  const [selected, setSelected] = useState<Map<number, Task>>(new Map())
  const [linked, setLinked] = useState(0)
  // Set once the notice about tasks that move from another goal is shown. The next press applies.
  const [confirming, setConfirming] = useState(false)
  const tasks = useProductTasks(goal.productId, { ...baseFilters, search }, page)
  const { canEdit } = useTaskPermissions()
  const link = useLinkTasks(goal.id)
  const listId = useId()
  const full = selected.size >= LINK_TASKS_LIMIT

  // Tasks that belong to another goal move to this one. Each source goal is named once.
  const moving = [...selected.values()].filter((task) => task.goal && task.goal.id !== goal.id)
  const sources = [...new Map(moving.map((task) => [task.goal!.id, task.goal!.title])).values()]

  function toggle(task: Task) {
    setConfirming(false)
    setSelected((current) => {
      const next = new Map(current)
      if (next.has(task.id)) next.delete(task.id)
      else if (next.size < LINK_TASKS_LIMIT) next.set(task.id, task)
      return next
    })
  }

  function submit() {
    if (moving.length > 0 && !confirming) {
      setConfirming(true)
      return
    }
    setConfirming(false)
    const chosen = [...selected.values()]
    setLinked(0)
    link.mutate(
      { tasks: chosen, onProgress: setLinked },
      {
        onSuccess: (result) => {
          if (!result.failure) {
            onClose()
            return
          }
          // What was linked is done. The refused task and the ones after it stay selected.
          setSelected(new Map(chosen.slice(result.linked).map((task) => [task.id, task])))
        },
      },
    )
  }

  let content
  if (tasks.isError && !tasks.data) {
    content = <LoadError title="Tasks could not be loaded" error={tasks.error} onRetry={() => void tasks.refetch()} />
  } else if (!tasks.data) {
    content = (
      <div role="status" className="space-y-2">
        <span className="sr-only">Loading tasks…</span>
        <Skeleton className="h-12 w-full" />
        <Skeleton className="h-12 w-full" />
        <Skeleton className="h-12 w-full" />
      </div>
    )
  } else if (tasks.data.items.length === 0) {
    content = (
      <p className="rounded-lg bg-highlight px-3 py-6 text-center text-body-md text-muted-foreground">
        {search.trim() ? 'No tasks match your search.' : 'This product has no tasks yet.'}
      </p>
    )
  } else {
    content = (
      <>
        <ul id={listId} className="divide-y rounded-lg border">
          {tasks.data.items.map((task) => {
            const alreadyLinked = task.goal?.id === goal.id
            const allowed = canEdit(task)
            const checked = selected.has(task.id)
            const disabled = link.isPending || alreadyLinked || !allowed || (full && !checked)
            const reason = alreadyLinked
              ? 'Already linked'
              : !allowed
                ? 'Only the assignee, the reporter, leads and administrators can link it'
                : undefined
            return (
              <li key={task.id}>
                <label
                  className={cn(
                    'flex items-start gap-3 px-3 py-2.5',
                    disabled ? 'cursor-not-allowed opacity-60' : 'cursor-pointer hover:bg-highlight',
                  )}
                >
                  <input
                    type="checkbox"
                    className="mt-0.5 size-4 shrink-0 accent-primary"
                    checked={checked}
                    disabled={disabled}
                    onChange={() => toggle(task)}
                  />
                  <span className="min-w-0 flex-1 space-y-1">
                    <span className="block text-body-md font-medium wrap-anywhere">{task.title}</span>
                    <span className="flex flex-wrap items-center gap-2">
                      <TaskStatusBadge status={task.status} />
                      {/* A task of another goal moves to this one. */}
                      {!alreadyLinked && <GoalChip goal={task.goal} />}
                      {reason && <span className="text-body-sm text-muted-foreground">{reason}</span>}
                    </span>
                  </span>
                </label>
              </li>
            )
          })}
        </ul>
        <Pagination metadata={tasks.data.metadata} onPageChange={setPage} />
      </>
    )
  }

  return (
    <Dialog open onOpenChange={(open) => !open && !link.isPending && onClose()}>
      <DialogContent className="max-h-[calc(100svh-2rem)] overflow-y-auto sm:max-w-xl">
        <DialogHeader className="pr-8">
          <DialogTitle>Link tasks</DialogTitle>
          <DialogDescription>
            Choose up to {LINK_TASKS_LIMIT} tasks of this product to count towards “{goal.title}”. A task that already has
            another goal moves to this one.
          </DialogDescription>
        </DialogHeader>
        <div className="space-y-3">
          <SearchBox
            value={search}
            onCommit={(next) => {
              setSearch(next)
              setPage(0)
            }}
          />
          {content}
          {confirming && moving.length > 0 && (
            <p role="alert" className="rounded-lg bg-warning-surface px-3 py-2 text-body-sm text-warning-surface-foreground">
              {moving.length === 1 ? '1 task moves' : `${moving.length} tasks move`} from another goal:{' '}
              {sources.slice(0, 3).map((title) => `“${title}”`).join(', ')}
              {sources.length > 3 && ` and ${sources.length - 3} more`}. Press “Confirm” to move{' '}
              {moving.length === 1 ? 'it' : 'them'}.
            </p>
          )}
          <p role="status" className="text-body-sm text-muted-foreground">
            {link.isPending
              ? `Linking ${linked} of ${selected.size}…`
              : `${selected.size} of ${LINK_TASKS_LIMIT} selected${full ? '. That is the most for one action.' : ''}`}
          </p>
          <div className="flex flex-col-reverse gap-2 sm:flex-row sm:justify-end">
            <Button type="button" variant="outline" disabled={link.isPending} onClick={onClose}>
              Cancel
            </Button>
            <Button type="button" disabled={link.isPending || selected.size === 0} onClick={submit}>
              {link.isPending && <LoaderCircle aria-hidden className="animate-spin" />}
              {confirming ? 'Confirm' : selected.size === 0 ? 'Link tasks' : selected.size === 1 ? 'Link 1 task' : `Link ${selected.size} tasks`}
            </Button>
          </div>
        </div>
      </DialogContent>
    </Dialog>
  )
}
