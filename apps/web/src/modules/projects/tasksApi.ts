import { apiRequest, fetchPage } from '@/lib/api'
import type { Page } from '@/lib/types'
import { fetchMembers } from '@/modules/core/api'
import { LIST_PAGE_SIZE, type Team } from './api'

export const TASK_STATUSES = ['TODO', 'IN_PROGRESS', 'IN_REVIEW', 'DONE'] as const
export type TaskStatus = (typeof TASK_STATUSES)[number]

export const TASK_PRIORITIES = ['LOW', 'MEDIUM', 'HIGH', 'URGENT'] as const
export type TaskPriority = (typeof TASK_PRIORITIES)[number]

export const TASK_SORT_KEYS = ['createdOn', 'dueDate', 'priority'] as const
export type TaskSortKey = (typeof TASK_SORT_KEYS)[number]
export type SortDirection = 'asc' | 'desc'

/** Larger than any column, so that a move to it lands at the end. The API clamps the position. */
export const END_OF_COLUMN = 2_147_483_647

const MAX_PAGE_SIZE = 100

export type Task = {
  id: number
  title: string
  description: string | null
  status: TaskStatus
  priority: TaskPriority
  /** The name is null for someone who is no longer in the organization. */
  assignee: { id: number; name: string | null; active: boolean } | null
  reporter: { id: number; name: string | null }
  productId: number
  productName: string
  team: { id: number; name: string } | null
  /** The goal the task counts towards. */
  goal: { id: number; title: string } | null
  /** A calendar date, yyyy-MM-dd. */
  dueDate: string | null
  overdue: boolean
  position: number
  createdOn: string
  updatedOn: string
}

export type TaskInput = {
  title: string
  description: string | null
  priority: TaskPriority
  assigneeId: number | null
  teamId: number | null
  dueDate: string | null
  /** Saving a task without a goal unlinks it. */
  goalId: number | null
}

export type CreateTaskInput = TaskInput & { status: TaskStatus }

export type Board = {
  columns: Record<TaskStatus, Task[]>
  /** True when the product has more tasks than the board holds. */
  truncated: boolean
  limit: number
}

type BoardMetadata = { itemCount: number; limit: number; truncated: boolean }

export type TaskFilters = {
  search: string
  status: TaskStatus | null
  priority: TaskPriority | null
  assigneeId: number | null
  teamId: number | null
  goalId: number | null
  overdue: boolean
  sort: TaskSortKey
  direction: SortDirection
}

function filterQuery(filters: TaskFilters, page: number) {
  const params = new URLSearchParams()
  const search = filters.search.trim()
  if (search) params.set('search', search)
  if (filters.status) params.set('status', filters.status)
  if (filters.priority) params.set('priority', filters.priority)
  if (filters.assigneeId !== null) params.set('assigneeId', String(filters.assigneeId))
  if (filters.teamId !== null) params.set('teamId', String(filters.teamId))
  if (filters.goalId !== null) params.set('goalId', String(filters.goalId))
  if (filters.overdue) params.set('overdue', 'true')
  params.set('sort', filters.sort)
  params.set('direction', filters.direction)
  params.set('page', String(page))
  params.set('size', String(LIST_PAGE_SIZE))
  return params.toString()
}

async function fetchTaskPage(path: string, filters: TaskFilters, page: number, signal?: AbortSignal): Promise<Page<Task>> {
  const { data, metadata } = await apiRequest<Task[]>(`${path}?${filterQuery(filters, page)}`, { signal })
  return {
    items: data,
    metadata: metadata ?? { currentPage: page, pageSize: LIST_PAGE_SIZE, totalPages: 1, totalItems: data.length },
  }
}

export const fetchProductTasks = (productId: number, filters: TaskFilters, page: number, signal?: AbortSignal) =>
  fetchTaskPage(`/api/products/${productId}/tasks`, filters, page, signal)

export const fetchMyTasks = (filters: TaskFilters, page: number, signal?: AbortSignal) =>
  fetchTaskPage('/api/tasks/mine', filters, page, signal)

/** The board of a product. The goal is the only filter that the board endpoint takes. */
export async function fetchBoard(productId: number, goalId: number | null, signal?: AbortSignal): Promise<Board> {
  const { data, metadata } = await apiRequest<{ columns: Partial<Record<TaskStatus, Task[]>> }, BoardMetadata>(
    `/api/products/${productId}/board${goalId === null ? '' : `?goalId=${goalId}`}`,
    { signal },
  )
  return {
    columns: {
      TODO: data.columns.TODO ?? [],
      IN_PROGRESS: data.columns.IN_PROGRESS ?? [],
      IN_REVIEW: data.columns.IN_REVIEW ?? [],
      DONE: data.columns.DONE ?? [],
    },
    truncated: metadata?.truncated ?? false,
    limit: metadata?.limit ?? 0,
  }
}

export const fetchTask = async (id: number, signal?: AbortSignal) =>
  (await apiRequest<Task>(`/api/tasks/${id}`, { signal })).data

export const createTask = async (productId: number, input: CreateTaskInput) =>
  (await apiRequest<Task>(`/api/products/${productId}/tasks`, { method: 'POST', body: input })).data

export const updateTask = async (id: number, input: TaskInput) =>
  (await apiRequest<Task>(`/api/tasks/${id}`, { method: 'PUT', body: input })).data

export const moveTask = async (id: number, status: TaskStatus, position: number) =>
  (await apiRequest<Task>(`/api/tasks/${id}/move`, { method: 'PATCH', body: { status, position } })).data

export const deleteTask = async (id: number) => {
  await apiRequest<void>(`/api/tasks/${id}`, { method: 'DELETE' })
}

/** A person who can be named on a task. */
export type TaskMember = { id: number; name: string; active: boolean }

/** The first page of the organization's members, deactivated ones included. */
export async function fetchTaskMembers(signal?: AbortSignal): Promise<TaskMember[]> {
  const { items } = await fetchMembers(0, MAX_PAGE_SIZE, signal)
  return items.map(({ userId, name, active }) => ({ id: userId, name, active }))
}

/** Every team of one product. */
export async function fetchProductTeams(productId: number, signal?: AbortSignal): Promise<Team[]> {
  return (await fetchPage<Team>(`/api/products/${productId}/teams`, 0, MAX_PAGE_SIZE, signal)).items
}

export const COMMENT_MAX_LENGTH = 4000
export const COMMENT_PAGE_SIZE = 20

export type TaskComment = {
  id: number
  taskId: number
  body: string
  /** The name is null for someone who is no longer in the organization. */
  author: { id: number; name: string | null; active: boolean }
  createdOn: string
  updatedOn: string
  edited: boolean
}

/** One page of the comments of a task, the oldest first. */
export async function fetchComments(taskId: number, page: number, signal?: AbortSignal): Promise<Page<TaskComment>> {
  return fetchPage<TaskComment>(`/api/tasks/${taskId}/comments`, page, COMMENT_PAGE_SIZE, signal)
}

export const addComment = async (taskId: number, body: string) =>
  (await apiRequest<TaskComment>(`/api/tasks/${taskId}/comments`, { method: 'POST', body: { body } })).data

export const editComment = async (id: number, body: string) =>
  (await apiRequest<TaskComment>(`/api/comments/${id}`, { method: 'PUT', body: { body } })).data

export const deleteComment = async (id: number) => {
  await apiRequest<void>(`/api/comments/${id}`, { method: 'DELETE' })
}
