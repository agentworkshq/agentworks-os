import { Calendar } from 'lucide-react'
import { formatCalendarDate } from '@/lib/format'
import { cn } from '@/lib/utils'
import type { Task } from '../tasksApi'

/** The due date of a task, in red when the task is overdue. Nothing is shown without a date. */
export function TaskDueDate({ task, className }: { task: Pick<Task, 'dueDate' | 'overdue'>; className?: string }) {
  if (!task.dueDate) return <span className="text-subtle-foreground">–</span>
  return (
    <span
      className={cn(
        'inline-flex items-center gap-1.5 whitespace-nowrap text-body-sm',
        task.overdue ? 'font-medium text-destructive-surface-foreground' : 'text-muted-foreground',
        className,
      )}
    >
      <Calendar aria-hidden className="size-3.5 shrink-0" />
      {formatCalendarDate(task.dueDate)}
      {task.overdue && <span className="sr-only">(overdue)</span>}
    </span>
  )
}
