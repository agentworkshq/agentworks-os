import { Flag } from 'lucide-react'
import { cn } from '@/lib/utils'
import type { Task } from '../tasksApi'

/** The goal a task counts towards. Nothing is shown for a task without one. */
export function GoalChip({ goal, className }: { goal: Task['goal']; className?: string }) {
  if (!goal) return null
  return (
    <span
      title={goal.title}
      className={cn(
        'inline-flex max-w-full items-center gap-1 rounded-md bg-highlight px-1.5 py-0.5 text-body-sm text-muted-foreground',
        className,
      )}
    >
      <Flag aria-hidden className="size-3 shrink-0" />
      <span className="sr-only">Goal: </span>
      <span className="truncate">{goal.title}</span>
    </span>
  )
}
