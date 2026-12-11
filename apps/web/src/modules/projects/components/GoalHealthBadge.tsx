import { StatusBadge } from '@/components/StatusBadge'
import { goalHealthLabels } from '../goalLabels'
import type { GoalHealth } from '../goalsApi'

const healthTones = {
  ON_TRACK: 'success',
  AT_RISK: 'warning',
  OVERDUE: 'danger',
  NOT_STARTED: 'neutral',
  ACHIEVED: 'primary',
  ARCHIVED: 'muted',
} as const

export function GoalHealthBadge({ health }: { health: GoalHealth }) {
  return <StatusBadge tone={healthTones[health]}>{goalHealthLabels[health]}</StatusBadge>
}
