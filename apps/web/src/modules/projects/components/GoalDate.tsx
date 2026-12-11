import { Calendar } from 'lucide-react'
import { formatCalendarDate } from '@/lib/format'
import { cn } from '@/lib/utils'

type GoalDateProps = {
  date: string | null
  /** Shows the date in red. */
  overdue?: boolean
  className?: string
}

/** A calendar date of a goal. Nothing but a dash is shown without one. */
export function GoalDate({ date, overdue, className }: GoalDateProps) {
  if (!date) return <span className="text-subtle-foreground">–</span>
  return (
    <span
      className={cn(
        'inline-flex items-center gap-1.5 whitespace-nowrap text-body-sm',
        overdue ? 'font-medium text-destructive-surface-foreground' : 'text-muted-foreground',
        className,
      )}
    >
      <Calendar aria-hidden className="size-3.5 shrink-0" />
      {formatCalendarDate(date)}
      {overdue && <span className="sr-only">(overdue)</span>}
    </span>
  )
}
