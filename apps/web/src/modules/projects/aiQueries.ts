import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useCurrentUser } from '@/modules/core/auth'
import { toastError } from '@/lib/notify'
import { goalsKey, overviewKey } from '@/lib/queryKeys'
import * as api from './aiApi'
import { createTask, type CreateTaskInput } from './tasksApi'

const statusKey = ['ai', 'status'] as const
const tasksKey = ['projects', 'tasks'] as const

/**
 * Whether the AI features are set up. Asked once and kept for the session: the answer rarely changes, and
 * a refusal that says AI is not configured switches it off at once. Without an answer, nothing is shown.
 */
export function useAiEnabled() {
  const { data: user } = useCurrentUser()
  const status = useQuery({
    queryKey: statusKey,
    queryFn: ({ signal }) => api.fetchAiStatus(signal),
    enabled: user !== undefined,
    staleTime: Infinity,
    gcTime: Infinity,
    retry: false,
    refetchOnWindowFocus: false,
    refetchOnReconnect: false,
  })
  return status.data?.enabled === true
}

/** Switches the features off for the rest of the session when the server says AI is not configured. */
function useSwitchOffWhenNotConfigured() {
  const queryClient = useQueryClient()
  return (error: Error) => {
    if (!api.isAiNotConfigured(error)) return
    queryClient.setQueryData<api.AiStatus>(statusKey, { enabled: false })
    toastError(error)
  }
}

/** Asks for task ideas. The answer is kept by the dialog that asked, in memory only. */
export function useSuggestTasks(goalId: number) {
  const switchOff = useSwitchOffWhenNotConfigured()
  return useMutation({
    mutationFn: (input: { focus: string | null; count: number }) => api.requestTaskSuggestions(goalId, input),
    onError: switchOff,
  })
}

/** Asks for a summary. The answer lives in the state of this mutation, so it is gone with the panel. */
export function useSummarizeTask(taskId: number) {
  const switchOff = useSwitchOffWhenNotConfigured()
  return useMutation({
    mutationFn: () => api.requestTaskSummary(taskId),
    onError: switchOff,
  })
}

export type NewTask = Pick<CreateTaskInput, 'title' | 'description' | 'priority'>

export type AddTasksResult = {
  created: number
  /** The first task that was refused. The ones after it were not tried. */
  failure: { error: Error } | null
}

/** Creates the tasks on the goal, one request after the other, and stops at the first refusal. */
export function useAddSuggestedTasks(productId: number, goalId: number) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: async ({ tasks, onProgress }: { tasks: NewTask[]; onProgress: (created: number) => void }) => {
      let created = 0
      for (const task of tasks) {
        try {
          await createTask(productId, {
            ...task,
            status: 'TODO',
            assigneeId: null,
            teamId: null,
            dueDate: null,
            goalId,
          })
        } catch (error) {
          return { created, failure: { error: error instanceof Error ? error : new Error('The task could not be created.') } }
        }
        created += 1
        onProgress(created)
      }
      return { created, failure: null } satisfies AddTasksResult
    },
    // The goal, its linked tasks, the board and the summary all change with new tasks.
    onSettled: () =>
      Promise.all([goalsKey, tasksKey, overviewKey].map((queryKey) => queryClient.invalidateQueries({ queryKey }))),
  })
}
