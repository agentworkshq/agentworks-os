import { keepPreviousData, useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { toast } from 'sonner'
import { toastError } from '@/lib/notify'
import { goalsKey, overviewKey } from '@/lib/queryKeys'
import { fetchPage } from '@/lib/api'
import * as api from './goalsApi'
import { type Product } from './api'
import { useChange } from './queries'
import type { Task } from './tasksApi'

const keys = {
  list: (productId: number, filters: api.GoalFilters, page: number) =>
    [...goalsKey, 'list', productId, filters, page] as const,
  mine: (page: number) => [...goalsKey, 'mine', page] as const,
  options: (productId: number) => [...goalsKey, 'options', productId] as const,
  detail: (id: number) => [...goalsKey, 'detail', id] as const,
  productNames: ['projects', 'productNames'] as const,
}

/** A goal shows its tasks' figures and the tasks show their goal, so a change to either reloads both. */
const tasksKey = ['projects', 'tasks'] as const

export function useProductGoals(productId: number, filters: api.GoalFilters, page: number) {
  return useQuery({
    queryKey: keys.list(productId, filters, page),
    queryFn: ({ signal }) => api.fetchProductGoals(productId, filters, page, signal),
    placeholderData: keepPreviousData,
  })
}

export function useMyGoals(page: number) {
  return useQuery({
    queryKey: keys.mine(page),
    queryFn: ({ signal }) => api.fetchMyGoals(page, signal),
    placeholderData: keepPreviousData,
  })
}

/** The goals that a task of the product can be linked to or filtered by. */
export function useGoalOptions(productId: number) {
  return useQuery({
    queryKey: keys.options(productId),
    queryFn: ({ signal }) => api.fetchGoalOptions(productId, signal),
  })
}

export function useGoal(id: number) {
  return useQuery({
    queryKey: keys.detail(id),
    queryFn: ({ signal }) => api.fetchGoal(id, signal),
  })
}

/** The names of the organization's products, by id: a goal knows only the id of its product. */
export function useProductNames() {
  return useQuery({
    queryKey: keys.productNames,
    queryFn: async ({ signal }) => {
      const { items } = await fetchPage<Product>('/api/products', 0, 100, signal)
      return new Map(items.map((product) => [product.id, product.name]))
    },
  })
}

export const goalFormFields = ['title', 'description', 'status', 'ownerId', 'startDate', 'dueDate'] as const

const staleAfterGoalChange = [goalsKey, tasksKey, overviewKey]

export function useSaveGoal(productId: number, id: number | undefined) {
  return useChange({
    change: (input: api.GoalInput) => (id === undefined ? api.createGoal(productId, input) : api.updateGoal(id, input)),
    stale: staleAfterGoalChange,
    success: id === undefined ? 'Goal created' : 'Goal saved',
    fields: goalFormFields,
  })
}

export function useDeleteGoal() {
  return useChange({
    change: api.deleteGoal,
    // The deleted goal itself is not reloaded: its page is being left.
    stale: [[...goalsKey, 'list'], [...goalsKey, 'mine'], [...goalsKey, 'options'], tasksKey, overviewKey],
    success: 'Goal deleted',
  })
}

type LinkInput = {
  tasks: Task[]
  onProgress: (linked: number) => void
}

/** Links tasks to a goal one request at a time. A refusal stops the rest and is shown as a notification. */
export function useLinkTasks(goalId: number) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: ({ tasks, onProgress }: LinkInput) => api.linkTasks(goalId, tasks, onProgress),
    onSuccess: ({ linked, failure }) => {
      if (linked > 0) toast.success(linked === 1 ? '1 task linked' : `${linked} tasks linked`)
      if (failure) toastError(failure.error)
    },
    onError: (error) => toastError(error),
    onSettled: () => Promise.all([goalsKey, tasksKey, overviewKey].map((queryKey) => queryClient.invalidateQueries({ queryKey }))),
  })
}
