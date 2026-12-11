import { NONE } from './taskForm'
import type { Goal, GoalInput, GoalStatus } from './goalsApi'

export type GoalForm = {
  title: string
  description: string
  owner: string
  status: GoalStatus
  startDate: string
  dueDate: string
}

export const goalFormLabels = {
  title: 'Title',
  description: 'Description',
  status: 'Status',
  ownerId: 'Owner',
  startDate: 'Start date',
  dueDate: 'Due date',
}

export const formFromGoal = (goal: Goal): GoalForm => ({
  title: goal.title,
  description: goal.description ?? '',
  owner: goal.owner ? String(goal.owner.id) : NONE,
  status: goal.status,
  startDate: goal.startDate ?? '',
  dueDate: goal.dueDate ?? '',
})

export const emptyGoalForm = (ownerId: number | undefined): GoalForm => ({
  title: '',
  description: '',
  owner: ownerId === undefined ? NONE : String(ownerId),
  status: 'ACTIVE',
  startDate: '',
  dueDate: '',
})

/** The request for a form. The dates are already in the yyyy-MM-dd form that a date input produces. */
export const goalInputFromForm = (form: GoalForm): GoalInput => ({
  title: form.title.trim(),
  description: form.description.trim() === '' ? null : form.description,
  status: form.status,
  ownerId: form.owner === NONE ? null : Number(form.owner),
  startDate: form.startDate === '' ? null : form.startDate,
  dueDate: form.dueDate === '' ? null : form.dueDate,
})

/** Both dates are yyyy-MM-dd, which sort the way the days do. */
export const startAfterDue = (form: Pick<GoalForm, 'startDate' | 'dueDate'>) =>
  form.startDate !== '' && form.dueDate !== '' && form.startDate > form.dueDate
