import { Link } from 'react-router'
import { cn } from '@/lib/utils'
import type { Goal } from '../goalsApi'
import { GoalDate } from './GoalDate'
import { GoalHealthBadge } from './GoalHealthBadge'
import { GoalOwner } from './GoalOwner'
import { GoalProgressBar } from './GoalProgressBar'

type GoalCardProps = {
  goal: Goal
  /** Shown above the title, for lists that mix several products. */
  productName?: string
}

/** One goal in a grid. The whole card opens the goal, through the link on its title. */
export function GoalCard({ goal, productName }: GoalCardProps) {
  const { progress } = goal
  return (
    <li
      className={cn(
        'relative flex flex-col gap-3 rounded-card border bg-card p-4 shadow-card',
        'focus-within:border-ring hover:border-subtle-foreground',
      )}
    >
      <div className="flex items-start justify-between gap-3">
        <div className="min-w-0">
          {productName && <p className="truncate text-body-sm text-muted-foreground">{productName}</p>}
          <h3 className="text-headline-sm wrap-anywhere line-clamp-2">
            <Link
              to={`/goals/${goal.id}`}
              className="rounded-sm outline-none after:absolute after:inset-0 after:rounded-card hover:text-link focus-visible:after:ring-0"
            >
              {goal.title}
            </Link>
          </h3>
        </div>
        <GoalHealthBadge health={goal.health} />
      </div>
      <div className="space-y-1.5">
        <GoalProgressBar percent={progress.percent} health={goal.health} label={`Progress of ${goal.title}`} />
        <div className="flex items-center justify-between gap-2 text-body-sm text-muted-foreground tabular-nums">
          <span>{progress.percent}%</span>
          <span>
            {progress.doneTasks} of {progress.totalTasks} {progress.totalTasks === 1 ? 'task' : 'tasks'}
          </span>
        </div>
      </div>
      <div className="mt-auto flex items-center justify-between gap-2 border-t pt-3">
        <GoalOwner owner={goal.owner} />
        <GoalDate date={goal.dueDate} overdue={goal.health === 'OVERDUE'} />
      </div>
    </li>
  )
}
