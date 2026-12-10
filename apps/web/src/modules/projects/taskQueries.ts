import { keepPreviousData, useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { toastError } from '@/lib/notify'
import { overviewKey } from '@/lib/queryKeys'
import { useChange } from './queries'
import * as api from './tasksApi'

const root = ['projects', 'tasks'] as const

const keys = {
  all: root,
  board: (productId: number) => [...root, 'board', productId] as const,
  list: (productId: number, filters: api.TaskFilters, page: number) =>
    [...root, 'list', productId, filters, page] as const,
  mine: (filters: api.TaskFilters, page: number) => [...root, 'mine', filters, page] as const,
  detail: (id: number) => [...root, 'detail', id] as const,
  members: ['projects', 'taskMembers'] as const,
  teams: (productId: number) => ['projects', 'teams', productId, 'all'] as const,
}

/** Everything that shows tasks: the board, the lists, My tasks, one task and the dashboard figures. */
const staleAfterChange = [keys.all, overviewKey]

/** After a delete the task itself is not reloaded: it is gone, and its panel is closing. */
const staleAfterDelete = [[...root, 'board'], [...root, 'list'], [...root, 'mine'], overviewKey]

export function useBoard(productId: number) {
  return useQuery({
    queryKey: keys.board(productId),
    queryFn: ({ signal }) => api.fetchBoard(productId, signal),
  })
}

export function useProductTasks(productId: number, filters: api.TaskFilters, page: number) {
  return useQuery({
    queryKey: keys.list(productId, filters, page),
    queryFn: ({ signal }) => api.fetchProductTasks(productId, filters, page, signal),
    placeholderData: keepPreviousData,
  })
}

export function useMyTasks(filters: api.TaskFilters, page: number) {
  return useQuery({
    queryKey: keys.mine(filters, page),
    queryFn: ({ signal }) => api.fetchMyTasks(filters, page, signal),
    placeholderData: keepPreviousData,
  })
}

export function useTask(id: number) {
  return useQuery({
    queryKey: keys.detail(id),
    queryFn: ({ signal }) => api.fetchTask(id, signal),
  })
}

/** The people who can be named on a task, deactivated ones included. */
export function useTaskMembers() {
  return useQuery({
    queryKey: keys.members,
    queryFn: ({ signal }) => api.fetchTaskMembers(signal),
  })
}

export function useProductTeams(productId: number) {
  return useQuery({
    queryKey: keys.teams(productId),
    queryFn: ({ signal }) => api.fetchProductTeams(productId, signal),
  })
}

export const taskFormFields = ['title', 'description', 'status', 'priority', 'assigneeId', 'teamId', 'dueDate'] as const

export function useCreateTask(productId: number) {
  return useChange({
    change: (input: api.CreateTaskInput) => api.createTask(productId, input),
    stale: staleAfterChange,
    success: 'Task created',
    fields: taskFormFields,
  })
}

type SaveTaskInput = {
  input: api.TaskInput
  /** Set when the status changed: the task goes to the end of that column. */
  moveTo?: api.TaskStatus
}

export function useSaveTask(id: number) {
  return useChange({
    change: async ({ input, moveTo }: SaveTaskInput) => {
      const saved = await api.updateTask(id, input)
      return moveTo ? api.moveTask(id, moveTo, api.END_OF_COLUMN) : saved
    },
    stale: staleAfterChange,
    success: 'Task saved',
    fields: taskFormFields,
  })
}

export function useDeleteTask() {
  return useChange({
    change: api.deleteTask,
    stale: staleAfterDelete,
    success: 'Task deleted',
  })
}

type MoveInput = {
  task: api.Task
  status: api.TaskStatus
  position: number
  /** The board as it was, to go back to when the server refuses. */
  previous: api.Board
  /** The board as it looks after the move. */
  next: api.Board
}

/** Moves a task and shows the result at once. A refusal puts the board back and says why. */
export function useMoveTask(productId: number) {
  const queryClient = useQueryClient()
  const boardKey = keys.board(productId)
  const mutation = useMutation({
    mutationFn: ({ task, status, position }: MoveInput) => api.moveTask(task.id, status, position),
    onError: (error, { previous }) => {
      queryClient.setQueryData(boardKey, previous)
      toastError(error)
    },
    onSettled: () => Promise.all(staleAfterChange.map((queryKey) => queryClient.invalidateQueries({ queryKey }))),
  })

  return (input: MoveInput) => {
    // A load that is still running would put the old order back over the new one.
    void queryClient.cancelQueries({ queryKey: boardKey })
    queryClient.setQueryData(boardKey, input.next)
    mutation.mutate(input)
  }
}
