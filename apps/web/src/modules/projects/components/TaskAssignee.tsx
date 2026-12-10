import { InitialsAvatar } from '@/components/InitialsAvatar'
import { StatusBadge } from '@/components/StatusBadge'
import { cn } from '@/lib/utils'
import { FORMER_MEMBER } from '../members'
import type { Task } from '../tasksApi'

type TaskAssigneeProps = {
  assignee: Task['assignee']
  /** Shows the initials only. The name is still there for screen readers. */
  compact?: boolean
}

export function TaskAssignee({ assignee, compact }: TaskAssigneeProps) {
  if (!assignee) return <span className="text-subtle-foreground">{compact ? <span className="sr-only">Unassigned</span> : 'Unassigned'}</span>
  const name = assignee.name ?? FORMER_MEMBER

  return (
    <span className="inline-flex min-w-0 items-center gap-2">
      <InitialsAvatar name={assignee.name} className={cn('size-6 text-caption', !assignee.active && 'opacity-60')} />
      <span className={cn('truncate text-body-md', compact && 'sr-only', !assignee.active && 'text-muted-foreground')}>
        {name}
      </span>
      {!assignee.active && <StatusBadge>Inactive</StatusBadge>}
    </span>
  )
}
