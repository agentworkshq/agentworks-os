import { cn } from '@/lib/utils'
import type { Task } from '../tasksApi'
import { TaskAssignee } from './TaskAssignee'
import { TaskDueDate } from './TaskDueDate'
import { GoalChip } from './GoalChip'
import { PriorityBadge } from './TaskBadges'

type TaskCardProps = {
  task: Task
  className?: string
}

/** What a task looks like on the board. The wrapper that makes it draggable adds the behavior. */
export function TaskCard({ task, className }: TaskCardProps) {
  return (
    <div className={cn('space-y-2 rounded-lg border bg-card p-3 shadow-card', className)}>
      <p className="line-clamp-2 text-body-md font-medium wrap-anywhere">{task.title}</p>
      <GoalChip goal={task.goal} />
      <div className="flex flex-wrap items-center gap-x-2 gap-y-1.5">
        <PriorityBadge priority={task.priority} />
        <TaskDueDate task={task} />
        <span className="ml-auto min-w-0">
          <TaskAssignee assignee={task.assignee} compact />
        </span>
      </div>
    </div>
  )
}
