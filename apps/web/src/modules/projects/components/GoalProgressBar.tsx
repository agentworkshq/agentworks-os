import { cn } from '@/lib/utils'
import type { GoalHealth } from '../goalsApi'

type GoalProgressBarProps = {
  percent: number
  health: GoalHealth
  /** Names the bar for assistive technology. */
  label: string
  className?: string
}

/** The share of finished tasks. It turns red once the goal is overdue. */
export function GoalProgressBar({ percent, health, label, className }: GoalProgressBarProps) {
  return (
    <div
      role="progressbar"
      aria-label={label}
      aria-valuemin={0}
      aria-valuemax={100}
      aria-valuenow={percent}
      className={cn('h-2 w-full overflow-hidden rounded-full bg-primary-soft', className)}
    >
      <div
        className={cn('h-full rounded-full', health === 'OVERDUE' ? 'bg-destructive' : 'bg-primary')}
        style={{ width: `${percent}%` }}
      />
    </div>
  )
}
