import type { CreateTaskInput, Task, TaskPriority, TaskStatus } from './tasksApi'

/** The value of a select that stands for "nobody" or "no team". */
export const NONE = 'none'

export type TaskForm = {
  title: string
  description: string
  status: TaskStatus
  priority: TaskPriority
  assignee: string
  team: string
  dueDate: string
}

export const formLabels = {
  title: 'Title',
  description: 'Description',
  status: 'Status',
  priority: 'Priority',
  assigneeId: 'Assignee',
  teamId: 'Team',
  dueDate: 'Due date',
}

export const formFromTask = (task: Task): TaskForm => ({
  title: task.title,
  description: task.description ?? '',
  status: task.status,
  priority: task.priority,
  assignee: task.assignee ? String(task.assignee.id) : NONE,
  team: task.team ? String(task.team.id) : NONE,
  dueDate: task.dueDate ?? '',
})

export const emptyForm = (status: TaskStatus): TaskForm => ({
  title: '',
  description: '',
  status,
  priority: 'MEDIUM',
  assignee: NONE,
  team: NONE,
  dueDate: '',
})

/** The request for a form. The date is already in the yyyy-MM-dd form that a date input produces. */
export const inputFromForm = (form: TaskForm): CreateTaskInput => ({
  title: form.title.trim(),
  description: form.description.trim() === '' ? null : form.description,
  status: form.status,
  priority: form.priority,
  assigneeId: form.assignee === NONE ? null : Number(form.assignee),
  teamId: form.team === NONE ? null : Number(form.team),
  dueDate: form.dueDate === '' ? null : form.dueDate,
})

export type Option = { value: string; label: string }
