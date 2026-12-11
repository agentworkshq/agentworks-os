import { apiRequest, fetchPage } from '@/lib/api'
import type { Page } from '@/lib/types'
import { updateTask, type Task, type TaskInput } from './tasksApi'

export const GOAL_STATUSES = ['ACTIVE', 'ACHIEVED', 'ARCHIVED'] as const
export type GoalStatus = (typeof GOAL_STATUSES)[number]

export const GOAL_HEALTHS = ['ON_TRACK', 'AT_RISK', 'OVERDUE', 'NOT_STARTED', 'ACHIEVED', 'ARCHIVED'] as const
export type GoalHealth = (typeof GOAL_HEALTHS)[number]

/** Goals shown on one page of the Goals tab and of My goals. */
export const GOAL_PAGE_SIZE = 6

/** The largest page the API serves. */
const MAX_PAGE_SIZE = 100

/** The most tasks that one "Link tasks" action takes. */
export const LINK_TASKS_LIMIT = 20

export type GoalProgress = {
  totalTasks: number
  doneTasks: number
  inProgressTasks: number
  overdueTasks: number
  /** The share of finished tasks, rounded down. 0 without tasks. */
  percent: number
}

export type Goal = {
  id: number
  productId: number
  productName: string
  title: string
  description: string | null
  status: GoalStatus
  /** The name is null for someone who is no longer in the organization. */
  owner: { id: number; name: string | null; active: boolean } | null
  /** A calendar date, yyyy-MM-dd. */
  startDate: string | null
  /** A calendar date, yyyy-MM-dd. */
  dueDate: string | null
  progress: GoalProgress
  health: GoalHealth
  createdOn: string
  updatedOn: string
}

export type GoalInput = {
  title: string
  description: string | null
  status: GoalStatus
  ownerId: number | null
  startDate: string | null
  dueDate: string | null
}

export type GoalFilters = {
  status: GoalStatus | null
  ownerId: number | null
}

function listQuery(filters: GoalFilters) {
  const params = new URLSearchParams()
  if (filters.status) params.set('status', filters.status)
  if (filters.ownerId !== null) params.set('ownerId', String(filters.ownerId))
  return params
}

export async function fetchProductGoals(
  productId: number,
  filters: GoalFilters,
  page: number,
  signal?: AbortSignal,
): Promise<Page<Goal>> {
  const params = listQuery(filters)
  params.set('page', String(page))
  params.set('size', String(GOAL_PAGE_SIZE))
  const { data, metadata } = await apiRequest<Goal[]>(`/api/products/${productId}/goals?${params}`, { signal })
  return {
    items: data,
    metadata: metadata ?? { currentPage: page, pageSize: GOAL_PAGE_SIZE, totalPages: 1, totalItems: data.length },
  }
}

/** The active goals of the logged-in user, in every product. */
export const fetchMyGoals = (page: number, signal?: AbortSignal) =>
  fetchPage<Goal>('/api/goals/mine', page, GOAL_PAGE_SIZE, signal)

/** The goals of a product that a task can be linked to or filtered by: the first page, by title. */
export async function fetchGoalOptions(productId: number, signal?: AbortSignal): Promise<Goal[]> {
  const { data } = await apiRequest<Goal[]>(
    `/api/products/${productId}/goals?sort=title&direction=asc&page=0&size=${MAX_PAGE_SIZE}`,
    { signal },
  )
  return data
}

export const fetchGoal = async (id: number, signal?: AbortSignal) =>
  (await apiRequest<Goal>(`/api/goals/${id}`, { signal })).data

export const createGoal = async (productId: number, input: GoalInput) =>
  (await apiRequest<Goal>(`/api/products/${productId}/goals`, { method: 'POST', body: input })).data

export const updateGoal = async (id: number, input: GoalInput) =>
  (await apiRequest<Goal>(`/api/goals/${id}`, { method: 'PUT', body: input })).data

export const deleteGoal = async (id: number) => {
  await apiRequest<void>(`/api/goals/${id}`, { method: 'DELETE' })
}

/** The request that saves a task as it is, with another goal. A PUT without a goal would unlink it. */
export const taskInputOf = (task: Task, goalId: number | null): TaskInput => ({
  title: task.title,
  description: task.description,
  priority: task.priority,
  assigneeId: task.assignee?.id ?? null,
  teamId: task.team?.id ?? null,
  dueDate: task.dueDate,
  goalId,
})

export type LinkResult = {
  linked: number
  /** The first task that was refused. The tasks after it were not tried. */
  failure: { task: Task; error: Error } | null
}

/** Links the tasks to the goal, one request after the other, and stops at the first refusal. */
export async function linkTasks(goalId: number, tasks: Task[], onProgress: (linked: number) => void): Promise<LinkResult> {
  let linked = 0
  for (const task of tasks) {
    try {
      await updateTask(task.id, taskInputOf(task, goalId))
    } catch (error) {
      return { linked, failure: { task, error: error instanceof Error ? error : new Error('The task could not be linked.') } }
    }
    linked += 1
    onProgress(linked)
  }
  return { linked, failure: null }
}
