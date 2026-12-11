import { ListChecks, Plus, SearchX } from 'lucide-react'
import { useState } from 'react'
import { Link } from 'react-router'
import { ActionMenu } from '@/components/ActionMenu'
import { DataTable, type DataTableColumn } from '@/components/DataTable'
import { EmptyState } from '@/components/EmptyState'
import { LoadError } from '@/components/LoadError'
import { Pagination } from '@/components/Pagination'
import { Button } from '@/components/ui/button'
import { formatDate } from '@/lib/format'
import { useGoalOptions } from '../goalQueries'
import { useTaskPermissions } from '../permissions'
import { useTaskListParams } from '../taskParams'
import { useProductTasks, useProductTeams } from '../taskQueries'
import type { Task } from '../tasksApi'
import { DeleteTaskDialog } from './DeleteTaskDialog'
import { PriorityBadge, TaskStatusBadge } from './TaskBadges'
import { TaskAssignee } from './TaskAssignee'
import { TaskDueDate } from './TaskDueDate'
import { GoalChip } from './GoalChip'
import { TaskFilterBar } from './TaskFilterBar'

type TaskListTabProps = {
  productId: number
  onOpenTask: (taskId: number) => void
  onNewTask: () => void
}

export function TaskListTab({ productId, onOpenTask, onNewTask }: TaskListTabProps) {
  const { filters, page, useLastPageFallback, goToPage, setFilters, toggleSort, hasFilters, clearFilters } =
    useTaskListParams()
  const tasks = useProductTasks(productId, filters, page)
  const teams = useProductTeams(productId)
  const goals = useGoalOptions(productId)
  const { canEdit, canDelete } = useTaskPermissions()
  const [deleting, setDeleting] = useState<Task | null>(null)
  const isPastEnd = useLastPageFallback(tasks.data?.metadata)

  const columns: DataTableColumn<Task>[] = [
    {
      id: 'title',
      header: 'Title',
      className: 'min-w-56 whitespace-normal',
      cell: (task) => (
        <div className="min-w-0 space-y-1">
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
          {task.goal && (
            <div>
              <Link
                to={`/goals/${task.goal.id}`}
                onClick={(event) => event.stopPropagation()}
                className="inline-flex max-w-full rounded-md outline-none hover:text-link focus-ring"
              >
                <GoalChip goal={task.goal} />
              </Link>
            </div>
          )}
        </div>
      ),
    },
    { id: 'status', header: 'Status', cell: (task) => <TaskStatusBadge status={task.status} /> },
    {
      id: 'priority',
      header: 'Priority',
      sortKey: 'priority',
      cell: (task) => <PriorityBadge priority={task.priority} />,
    },
    { id: 'assignee', header: 'Assignee', cell: (task) => <TaskAssignee assignee={task.assignee} /> },
    {
      id: 'team',
      header: 'Team',
      cell: (task) => <span className="text-body-md">{task.team?.name ?? <span className="text-subtle-foreground">–</span>}</span>,
    },
    { id: 'dueDate', header: 'Due date', sortKey: 'dueDate', cell: (task) => <TaskDueDate task={task} /> },
    {
      id: 'createdOn',
      header: 'Created',
      sortKey: 'createdOn',
      cell: (task) => <span className="text-body-sm whitespace-nowrap text-muted-foreground">{formatDate(task.createdOn)}</span>,
    },
    {
      id: 'actions',
      header: 'Actions',
      hideHeader: true,
      className: 'w-12',
      cell: (task) => (
        <div onClick={(event) => event.stopPropagation()}>
          <ActionMenu
            label={`Actions for ${task.title}`}
            onEdit={canEdit(task) ? () => onOpenTask(task.id) : undefined}
            onDelete={canDelete ? () => setDeleting(task) : undefined}
          />
        </div>
      ),
    },
  ]

  const newTaskButton = (
    <Button size="lg" onClick={onNewTask}>
      <Plus aria-hidden />
      New task
    </Button>
  )

  let content
  if (tasks.isError && !tasks.data) {
    content = <LoadError title="Tasks could not be loaded" error={tasks.error} onRetry={() => void tasks.refetch()} />
  } else if (tasks.data && tasks.data.metadata.totalItems === 0 && !isPastEnd) {
    content = hasFilters ? (
      <EmptyState icon={SearchX} title="No tasks match your filters" description="Try other filters or search words.">
        <Button variant="outline" onClick={clearFilters}>
          Clear filters
        </Button>
      </EmptyState>
    ) : (
      <EmptyState icon={ListChecks} title="No tasks yet" description="Create the first task of this product.">
        {newTaskButton}
      </EmptyState>
    )
  } else {
    content = (
      <>
        <DataTable
          columns={columns}
          rows={tasks.data?.items ?? []}
          rowKey={(task) => task.id}
          loading={!tasks.data || isPastEnd}
          sort={{ key: filters.sort, direction: filters.direction }}
          onSortChange={toggleSort}
          onRowClick={(task) => onOpenTask(task.id)}
        />
        {tasks.data && <Pagination metadata={tasks.data.metadata} onPageChange={goToPage} />}
      </>
    )
  }

  return (
    <div className="space-y-4">
      <TaskFilterBar filters={filters} onChange={setFilters} withAssignee teams={teams.data ?? []} goals={goals.data ?? []}>
        {newTaskButton}
      </TaskFilterBar>
      {content}
      {deleting && <DeleteTaskDialog task={deleting} onClose={() => setDeleting(null)} />}
    </div>
  )
}
