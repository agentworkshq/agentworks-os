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

export async function fetchBoard(productId: number, signal?: AbortSignal): Promise<Board> {
  const { data, metadata } = await apiRequest<{ columns: Partial<Record<TaskStatus, Task[]>> }, BoardMetadata>(
    `/api/products/${productId}/board`,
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
