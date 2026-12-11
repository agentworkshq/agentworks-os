import type { GoalHealth, GoalStatus } from './goalsApi'

export const goalStatusLabels: Record<GoalStatus, string> = {
  ACTIVE: 'Active',
  ACHIEVED: 'Achieved',
  ARCHIVED: 'Archived',
}

export const goalHealthLabels: Record<GoalHealth, string> = {
  ON_TRACK: 'On track',
  AT_RISK: 'At risk',
  OVERDUE: 'Overdue',
  NOT_STARTED: 'Not started',
  ACHIEVED: 'Achieved',
  ARCHIVED: 'Archived',
}
