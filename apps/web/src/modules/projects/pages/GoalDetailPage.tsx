import { FolderOpen, Link2, ListChecks, Pencil, SearchX, Sparkles, Trash2 } from 'lucide-react'
import { lazy, Suspense, useState } from 'react'
import { Link, useNavigate, useParams, useSearchParams } from 'react-router'
import { DataTable, type DataTableColumn } from '@/components/DataTable'
import { EmptyState } from '@/components/EmptyState'
import { LoadError } from '@/components/LoadError'
import { Pagination } from '@/components/Pagination'
import {
  Breadcrumb,
  BreadcrumbItem,
  BreadcrumbLink,
  BreadcrumbList,
  BreadcrumbPage,
  BreadcrumbSeparator,
} from '@/components/ui/breadcrumb'
import { Button } from '@/components/ui/button'
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select'
import { Skeleton } from '@/components/ui/skeleton'
import { usePageParam } from '@/lib/pageParam'
import { cn } from '@/lib/utils'
import { DeleteGoalDialog } from '../components/DeleteGoalDialog'
import { GoalDate } from '../components/GoalDate'
import { GoalDialog } from '../components/GoalDialog'
import { GoalHealthBadge } from '../components/GoalHealthBadge'
import { GoalOwner } from '../components/GoalOwner'
import { GoalProgressBar } from '../components/GoalProgressBar'
import { LinkTasksDialog } from '../components/LinkTasksDialog'
import { TaskAssignee } from '../components/TaskAssignee'
import { PriorityBadge, TaskStatusBadge } from '../components/TaskBadges'
import { TaskDueDate } from '../components/TaskDueDate'
import { TaskPanel } from '../components/TaskPanel'
import { goalStatusLabels } from '../goalLabels'
import { useGoal, useSaveGoal } from '../goalQueries'
import { GOAL_STATUSES, type Goal, type GoalStatus } from '../goalsApi'
import { useAiEnabled } from '../aiQueries'
import { usePermissions } from '../permissions'
import { isNotFound, useProduct } from '../queries'
import { useProductTasks } from '../taskQueries'
import type { Task, TaskFilters } from '../tasksApi'

// Loaded when first opened, so that it stays out of the main bundle.
const SuggestTasksDialog = lazy(async () => ({
  default: (await import('../components/SuggestTasksDialog')).SuggestTasksDialog,
}))

export function GoalDetailPage() {
  const { id } = useParams()
  const goalId = Number(id)
  // Anything but a positive whole number cannot name a goal.
  if (!/^[1-9]\d*$/.test(id ?? '') || !Number.isSafeInteger(goalId)) return <GoalNotFound />
  // The key resets the open dialogs and the page number when another goal is shown.
  return <GoalDetail key={goalId} goalId={goalId} />
}

function GoalNotFound() {
  return (
    <EmptyState icon={SearchX} title="Goal not found" description="It may have been deleted, or the address is wrong.">
      <Button asChild variant="outline">
        <Link to="/products">Back to products</Link>
      </Button>
    </EmptyState>
  )
}

function GoalDetail({ goalId }: { goalId: number }) {
  const goal = useGoal(goalId)

  // Checked first: a goal deleted elsewhere is still cached when the reload fails.
  if (isNotFound(goal.error)) return <GoalNotFound />
  if (goal.data) return <GoalContent goal={goal.data} />
  if (goal.isError) {
    return <LoadError title="The goal could not be loaded" error={goal.error} onRetry={() => void goal.refetch()} />
  }
  return (
    <div role="status" className="space-y-4">
      <span className="sr-only">Loading goal…</span>
      <Skeleton className="h-5 w-64" />
      <Skeleton className="h-8 w-80 max-w-full" />
      <Skeleton className="h-32 w-full" />
    </div>
  )
}

const linkedTaskFilters = (goalId: number): TaskFilters => ({
  search: '',
  status: null,
  priority: null,
  assigneeId: null,
  teamId: null,
  goalId,
  overdue: false,
  sort: 'createdOn',
  direction: 'desc',
})

function GoalContent({ goal }: { goal: Goal }) {
  const [dialog, setDialog] = useState<'edit' | 'delete' | 'link' | 'suggest' | null>(null)
  const [searchParams, setSearchParams] = useSearchParams()
  const navigate = useNavigate()
  const product = useProduct(goal.productId)
  const { canManageGoals } = usePermissions()
  const aiEnabled = useAiEnabled()
  const save = useSaveGoal(goal.productId, goal.id)
  const openTaskId = (() => {
    const value = searchParams.get('task')
    return value && /^[1-9]\d{0,14}$/.test(value) ? Number(value) : null
  })()
  const productAddress = `/products/${goal.productId}`
  const close = () => setDialog(null)

  function openTask(id: number | null) {
    setSearchParams(
      (current) => {
        const params = new URLSearchParams(current)
        if (id === null) params.delete('task')
        else params.set('task', String(id))
        return params
      },
      { replace: id === null },
    )
  }

  function changeStatus(status: GoalStatus) {
    save.mutate({
      title: goal.title,
      description: goal.description,
      status,
      ownerId: goal.owner?.id ?? null,
      startDate: goal.startDate,
      dueDate: goal.dueDate,
    })
  }

  const archived = goal.status === 'ARCHIVED'

  return (
    <div className="space-y-4">
      <div className="space-y-2">
        <Breadcrumb>
          <BreadcrumbList className="text-body-md">
            <BreadcrumbItem>
              <FolderOpen aria-hidden className="size-4" />
              <BreadcrumbLink asChild>
                <Link to="/products">Products</Link>
              </BreadcrumbLink>
            </BreadcrumbItem>
            <BreadcrumbSeparator>/</BreadcrumbSeparator>
            <BreadcrumbItem className="min-w-0">
              <BreadcrumbLink asChild>
                <Link to={productAddress} className="wrap-anywhere">
                  {product.data?.name ?? 'Product'}
                </Link>
              </BreadcrumbLink>
            </BreadcrumbItem>
            <BreadcrumbSeparator>/</BreadcrumbSeparator>
            <BreadcrumbItem>
              <BreadcrumbLink asChild>
                <Link to={`${productAddress}?tab=goals`}>Goals</Link>
              </BreadcrumbLink>
            </BreadcrumbItem>
            <BreadcrumbSeparator>/</BreadcrumbSeparator>
            <BreadcrumbItem className="min-w-0">
              <BreadcrumbPage className="font-medium wrap-anywhere">{goal.title}</BreadcrumbPage>
            </BreadcrumbItem>
          </BreadcrumbList>
        </Breadcrumb>
        <div className="flex flex-wrap items-center justify-between gap-x-4 gap-y-3">
          <div className="flex min-w-0 flex-wrap items-center gap-3">
            <h1 className="text-headline-lg wrap-anywhere">{goal.title}</h1>
            <GoalHealthBadge health={goal.health} />
          </div>
          <div className="flex flex-wrap items-center gap-2">
            {canManageGoals ? (
              <>
                <Select value={goal.status} disabled={save.isPending} onValueChange={(value) => changeStatus(value as GoalStatus)}>
                  <SelectTrigger aria-label="Status of the goal" className="min-w-40">
                    <SelectValue />
                  </SelectTrigger>
                  <SelectContent position="popper">
                    {GOAL_STATUSES.map((status) => (
                      <SelectItem key={status} value={status}>
                        {`Status: ${goalStatusLabels[status]}`}
                      </SelectItem>
                    ))}
                  </SelectContent>
                </Select>
                <Button variant="outline" onClick={() => setDialog('edit')}>
                  <Pencil aria-hidden />
                  Edit
                </Button>
                <Button variant="outline" className="text-destructive hover:bg-destructive-surface" onClick={() => setDialog('delete')}>
                  <Trash2 aria-hidden />
                  Delete
                </Button>
              </>
            ) : (
              <p className="text-body-md text-muted-foreground">Status: {goalStatusLabels[goal.status]}</p>
            )}
          </div>
        </div>
      </div>

      <div className="grid gap-4 lg:grid-cols-3">
        <ProgressCard goal={goal} />
        <DetailsCard goal={goal} />
      </div>

      <LinkedTasks
        goal={goal}
        archived={archived}
        onOpenTask={openTask}
        onLink={() => setDialog('link')}
        onSuggest={canManageGoals && aiEnabled ? () => setDialog('suggest') : undefined}
      />

      {openTaskId !== null && <TaskPanel taskId={openTaskId} onClose={() => openTask(null)} />}
      {dialog === 'edit' && <GoalDialog productId={goal.productId} goal={goal} onClose={close} />}
      {dialog === 'link' && <LinkTasksDialog goal={goal} onClose={close} />}
      {dialog === 'suggest' && canManageGoals && aiEnabled && (
        <Suspense fallback={null}>
          <SuggestTasksDialog goal={goal} onClose={close} />
        </Suspense>
      )}
      {dialog === 'delete' && (
        <DeleteGoalDialog
          goal={goal}
          onDeleted={() => void navigate(`${productAddress}?tab=goals`, { replace: true })}
          onClose={close}
        />
      )}
    </div>
  )
}

function ProgressCard({ goal }: { goal: Goal }) {
  const { progress } = goal
  const tiles = [
    { label: 'Total', value: progress.totalTasks, alert: false },
    { label: 'Done', value: progress.doneTasks, alert: false },
    { label: 'In progress', value: progress.inProgressTasks, alert: false },
    { label: 'Overdue', value: progress.overdueTasks, alert: progress.overdueTasks > 0 },
  ]

  return (
    <section aria-labelledby="progress-heading" className="space-y-4 rounded-card border bg-card p-4 shadow-card lg:col-span-2">
      <h2 id="progress-heading" className="text-headline-sm">
        Progress
      </h2>
      <div className="space-y-2">
        <div className="flex flex-wrap items-baseline gap-x-3">
          <p className="text-headline-xl tabular-nums">{progress.percent}%</p>
          <p className="text-body-md text-muted-foreground">
            {progress.doneTasks} of {progress.totalTasks} {progress.totalTasks === 1 ? 'task' : 'tasks'} completed
          </p>
        </div>
        <GoalProgressBar percent={progress.percent} health={goal.health} label="Progress of the goal" className="h-2.5" />
      </div>
      <dl className="grid grid-cols-2 gap-3 sm:grid-cols-4">
        {tiles.map(({ label, value, alert }) => (
          <div key={label} className="rounded-lg bg-highlight px-3 py-2">
            <dt className="text-label-sm text-muted-foreground uppercase">{label}</dt>
            <dd className={cn('text-headline-md tabular-nums', alert && 'text-destructive-surface-foreground')}>{value}</dd>
          </div>
        ))}
      </dl>
    </section>
  )
}

function DetailsCard({ goal }: { goal: Goal }) {
  return (
    <section aria-labelledby="details-heading" className="space-y-4 rounded-card border bg-card p-4 shadow-card">
      <h2 id="details-heading" className="text-headline-sm">
        Details
      </h2>
      <dl className="space-y-3 text-body-md">
        <div className="flex items-center justify-between gap-3">
          <dt className="text-muted-foreground">Owner</dt>
          <dd className="min-w-0">
            <GoalOwner owner={goal.owner} />
          </dd>
        </div>
        <div className="flex items-center justify-between gap-3">
          <dt className="text-muted-foreground">Start date</dt>
          <dd>
            <GoalDate date={goal.startDate} />
          </dd>
        </div>
        <div className="flex items-center justify-between gap-3">
          <dt className="text-muted-foreground">Due date</dt>
          <dd>
            <GoalDate date={goal.dueDate} overdue={goal.health === 'OVERDUE'} />
          </dd>
        </div>
        <div className="space-y-1">
          <dt className="text-muted-foreground">Description</dt>
          <dd className="whitespace-pre-wrap wrap-anywhere">
            {goal.description ?? <span className="text-subtle-foreground">No description</span>}
          </dd>
        </div>
      </dl>
    </section>
  )
}

type LinkedTasksProps = {
  goal: Goal
  archived: boolean
  onOpenTask: (taskId: number) => void
  onLink: () => void
  /** Set only for people who may use the AI task ideas, and only when AI is set up. */
  onSuggest?: () => void
}

function LinkedTasks({ goal, archived, onOpenTask, onLink, onSuggest }: LinkedTasksProps) {
  const { page, goToPage, useLastPageFallback } = usePageParam()
  const tasks = useProductTasks(goal.productId, linkedTaskFilters(goal.id), page)
  const isPastEnd = useLastPageFallback(tasks.data?.metadata)

  const columns: DataTableColumn<Task>[] = [
    {
      id: 'title',
      header: 'Title',
      className: 'min-w-56 whitespace-normal',
      cell: (task) => (
        <button
          type="button"
          onClick={(event) => {
            event.stopPropagation()
            onOpenTask(task.id)
          }}
          className="rounded-sm text-left text-body-md font-medium wrap-anywhere outline-none hover:text-link focus-ring"
        >
          {task.title}
        </button>
      ),
    },
    { id: 'status', header: 'Status', cell: (task) => <TaskStatusBadge status={task.status} /> },
    { id: 'priority', header: 'Priority', cell: (task) => <PriorityBadge priority={task.priority} /> },
    { id: 'assignee', header: 'Assignee', cell: (task) => <TaskAssignee assignee={task.assignee} /> },
    { id: 'dueDate', header: 'Due date', cell: (task) => <TaskDueDate task={task} /> },
  ]

  const linkButton = (
    <Button size="lg" disabled={archived} title={archived ? 'An archived goal takes no new tasks' : undefined} onClick={onLink}>
      <Link2 aria-hidden />
      Link tasks
    </Button>
  )

  const suggestButton = onSuggest && (
    <Button
      size="lg"
      variant="secondary"
      disabled={archived}
      title={archived ? 'An archived goal takes no new tasks' : undefined}
      onClick={onSuggest}
    >
      <Sparkles aria-hidden />
      Suggest tasks
    </Button>
  )

  let content
  if (tasks.isError && !tasks.data) {
    content = <LoadError title="Tasks could not be loaded" error={tasks.error} onRetry={() => void tasks.refetch()} />
  } else if (tasks.data && tasks.data.metadata.totalItems === 0 && !isPastEnd) {
    content = (
      <EmptyState
        icon={ListChecks}
        title="No tasks linked to this goal yet"
        description="Link tasks of this product to follow their progress here."
      >
        <div className="flex flex-wrap justify-center gap-2">
          {linkButton}
          {suggestButton}
        </div>
      </EmptyState>
    )
  } else {
    const metadata = tasks.data?.metadata
    content = (
      <>
        <DataTable
          columns={columns}
          rows={tasks.data?.items ?? []}
          rowKey={(task) => task.id}
          loading={!tasks.data || isPastEnd}
          onRowClick={(task) => onOpenTask(task.id)}
        />
        {metadata && (
          <div className="flex flex-wrap items-center justify-between gap-3">
            <p className="text-body-sm text-muted-foreground">
              Showing {metadata.currentPage * metadata.pageSize + 1} to{' '}
              {metadata.currentPage * metadata.pageSize + (tasks.data?.items.length ?? 0)} of {metadata.totalItems}{' '}
              {metadata.totalItems === 1 ? 'task' : 'tasks'}
            </p>
            <Pagination metadata={metadata} onPageChange={goToPage} />
          </div>
        )}
      </>
    )
  }

  const hasTasks = (tasks.data?.metadata.totalItems ?? 0) > 0

  return (
    <section aria-labelledby="linked-heading" className="space-y-3">
      <div className="flex items-center justify-between gap-3">
        <h2 id="linked-heading" className="text-headline-sm">
          Linked tasks
        </h2>
        {hasTasks && (
          <div className="flex flex-wrap items-center gap-2">
            {suggestButton}
            {linkButton}
          </div>
        )}
      </div>
      {content}
    </section>
  )
}
