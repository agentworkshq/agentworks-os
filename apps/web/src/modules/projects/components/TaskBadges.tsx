import { StatusBadge } from '@/components/StatusBadge'
import { priorityLabels, statusLabels } from '../taskLabels'
import type { TaskPriority, TaskStatus } from '../tasksApi'

const priorityTones = {
  LOW: 'neutral',
  MEDIUM: 'active',
  HIGH: 'warning',
  URGENT: 'danger',
} as const

const statusTones = {
  TODO: 'neutral',
  IN_PROGRESS: 'active',
  IN_REVIEW: 'active',
  DONE: 'success',
} as const

export function PriorityBadge({ priority }: { priority: TaskPriority }) {
  return (
    <StatusBadge tone={priorityTones[priority]} dot={priority === 'URGENT'}>
      {priorityLabels[priority]}
    </StatusBadge>
  )
}

export function TaskStatusBadge({ status }: { status: TaskStatus }) {
  return <StatusBadge tone={statusTones[status]}>{statusLabels[status]}</StatusBadge>
}
