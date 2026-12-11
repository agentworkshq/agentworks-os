import { keepPreviousData, useInfiniteQuery, useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { toastError } from '@/lib/notify'
import { goalsKey, overviewKey } from '@/lib/queryKeys'
import { useChange } from './queries'
import * as api from './tasksApi'

const root = ['projects', 'tasks'] as const

const keys = {
  all: root,
  board: (productId: number, goalId: number | null) => [...root, 'board', productId, goalId] as const,
  list: (productId: number, filters: api.TaskFilters, page: number) =>
    [...root, 'list', productId, filters, page] as const,
  mine: (filters: api.TaskFilters, page: number) => [...root, 'mine', filters, page] as const,
  detail: (id: number) => [...root, 'detail', id] as const,
  comments: (taskId: number) => [...root, 'comments', taskId] as const,
  members: ['projects', 'taskMembers'] as const,
  teams: (productId: number) => ['projects', 'teams', productId, 'all'] as const,
}

/** Everything that shows tasks: the board, the lists, My tasks, one task, the goals' progress and the dashboard figures. */
const staleAfterChange = [keys.all, goalsKey, overviewKey]

/** After a delete the task itself is not reloaded: it is gone, and its panel is closing. */
const staleAfterDelete = [[...root, 'board'], [...root, 'list'], [...root, 'mine'], goalsKey, overviewKey]

export function useBoard(productId: number, goalId: number | null) {
  return useQuery({
    queryKey: keys.board(productId, goalId),
    queryFn: ({ signal }) => api.fetchBoard(productId, goalId, signal),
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

export const taskFormFields = ['title', 'description', 'status', 'priority', 'assigneeId', 'teamId', 'goalId', 'dueDate'] as const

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
export function useMoveTask(productId: number, goalId: number | null) {
  const queryClient = useQueryClient()
  const boardKey = keys.board(productId, goalId)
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

/** The comments of a task, a page at a time, the oldest first. */
export function useComments(taskId: number) {
  return useInfiniteQuery({
    queryKey: keys.comments(taskId),
    queryFn: ({ pageParam, signal }) => api.fetchComments(taskId, pageParam, signal),
    initialPageParam: 0,
    getNextPageParam: ({ metadata }) => (metadata.currentPage + 1 < metadata.totalPages ? metadata.currentPage + 1 : undefined),
  })
}

const commentFields = ['body'] as const

/** Only the comments of the task are stale after a change to one of them. */
export function useAddComment(taskId: number) {
  return useChange({
    change: (body: string) => api.addComment(taskId, body),
    stale: [keys.comments(taskId)],
    success: 'Comment added',
    fields: commentFields,
  })
}

export function useEditComment(taskId: number) {
  return useChange({
    change: ({ id, body }: { id: number; body: string }) => api.editComment(id, body),
    stale: [keys.comments(taskId)],
    success: 'Comment saved',
    fields: commentFields,
  })
}

export function useDeleteComment(taskId: number) {
  return useChange({
    change: api.deleteComment,
    stale: [keys.comments(taskId)],
    success: 'Comment deleted',
  })
}
