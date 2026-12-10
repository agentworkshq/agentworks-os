import { CircleCheckBig, SearchX } from 'lucide-react'
import { Link, useNavigate } from 'react-router'
import { DataTable, type DataTableColumn } from '@/components/DataTable'
import { EmptyState } from '@/components/EmptyState'
import { LoadError } from '@/components/LoadError'
import { PageHeader } from '@/components/PageHeader'
import { Pagination } from '@/components/Pagination'
import { Button } from '@/components/ui/button'
import { formatDate } from '@/lib/format'
import { PriorityBadge, TaskStatusBadge } from '../components/TaskBadges'
import { TaskDueDate } from '../components/TaskDueDate'
import { TaskFilterBar } from '../components/TaskFilterBar'
import { useTaskListParams } from '../taskParams'
import { useMyTasks } from '../taskQueries'
import type { Task } from '../tasksApi'

/** Where a task is shown: its product's board, with the task open. */
const taskAddress = (task: Task) => `/products/${task.productId}?tab=board&task=${task.id}`

const columns: DataTableColumn<Task>[] = [
  {
    id: 'title',
    header: 'Title',
    className: 'min-w-56 whitespace-normal',
    cell: (task) => (
      <div className="min-w-0">
        <Link
          to={taskAddress(task)}
          className="rounded-sm text-body-md font-medium wrap-anywhere outline-none hover:text-link focus-visible:ring-2 focus-visible:ring-ring"
        >
          {task.title}
        </Link>
        <p className="text-body-sm text-muted-foreground wrap-anywhere">{task.productName}</p>
      </div>
    ),
  },
  { id: 'status', header: 'Status', cell: (task) => <TaskStatusBadge status={task.status} /> },
  { id: 'priority', header: 'Priority', sortKey: 'priority', cell: (task) => <PriorityBadge priority={task.priority} /> },
  { id: 'dueDate', header: 'Due date', sortKey: 'dueDate', cell: (task) => <TaskDueDate task={task} /> },
  {
    id: 'createdOn',
    header: 'Created',
    sortKey: 'createdOn',
    cell: (task) => <span className="text-body-sm whitespace-nowrap text-muted-foreground">{formatDate(task.createdOn)}</span>,
  },
]

export function MyTasksPage() {
  const { filters, page, goToPage, useLastPageFallback, setFilters, toggleSort, hasFilters, clearFilters } =
    useTaskListParams()
  const tasks = useMyTasks(filters, page)
  const navigate = useNavigate()
  const isPastEnd = useLastPageFallback(tasks.data?.metadata)

  let content
  if (tasks.isError && !tasks.data) {
    content = <LoadError title="Your tasks could not be loaded" error={tasks.error} onRetry={() => void tasks.refetch()} />
  } else if (tasks.data && tasks.data.metadata.totalItems === 0 && !isPastEnd) {
    content = hasFilters ? (
      <EmptyState icon={SearchX} title="No tasks match your filters" description="Try other filters or search words.">
        <Button variant="outline" onClick={clearFilters}>
          Clear filters
        </Button>
      </EmptyState>
    ) : (
      <EmptyState
        icon={CircleCheckBig}
        title="Nothing assigned to you"
        description="Tasks that are assigned to you appear here."
      />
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
          onRowClick={(task) => void navigate(taskAddress(task))}
        />
        {tasks.data && <Pagination metadata={tasks.data.metadata} onPageChange={goToPage} />}
      </>
    )
  }

  return (
    <div className="space-y-page-md">
      <PageHeader
        title="My tasks"
        description={
          tasks.data
            ? `${tasks.data.metadata.totalItems} ${tasks.data.metadata.totalItems === 1 ? 'task' : 'tasks'} assigned to you`
            : undefined
        }
      />
      <TaskFilterBar filters={filters} onChange={setFilters} />
      {content}
    </div>
  )
}
