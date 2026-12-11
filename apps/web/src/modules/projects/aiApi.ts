import { ApiException, apiRequest } from '@/lib/api'
import type { TaskPriority } from './tasksApi'

/** The AI features are shown only when the server says they are set up. */
export type AiStatus = { enabled: boolean }

export const fetchAiStatus = async (signal?: AbortSignal) =>
  (await apiRequest<AiStatus>('/api/ai/status', { signal })).data

/** Error code of the server for "AI is not configured". */
export const AI_NOT_CONFIGURED = 'E048'

export const isAiNotConfigured = (error: unknown) =>
  error instanceof ApiException && error.errorCode === AI_NOT_CONFIGURED

export const SUGGESTION_COUNTS = [3, 4, 5, 6, 7, 8] as const
export const DEFAULT_SUGGESTION_COUNT = 5
export const FOCUS_MAX_LENGTH = 300
export const SUGGESTION_TITLE_MAX_LENGTH = 200
export const SUGGESTION_DESCRIPTION_MAX_LENGTH = 1000

export type TaskSuggestion = {
  title: string
  description: string
  priority: TaskPriority
}

export type SuggestionsResult = {
  suggestions: TaskSuggestion[]
  /** True when part of the goal's text or tasks was not sent. */
  inputTruncated: boolean
  /** True when suggestions were left out because a task or another suggestion had the same title. */
  droppedDuplicates: boolean
}

type SuggestionsMetadata = { inputTruncated?: boolean; droppedDuplicates?: boolean }

export async function requestTaskSuggestions(
  goalId: number,
  input: { focus: string | null; count: number },
): Promise<SuggestionsResult> {
  const body: { focus?: string; count: number } = { count: input.count }
  if (input.focus) body.focus = input.focus
  const { data, metadata } = await apiRequest<TaskSuggestion[], SuggestionsMetadata>(
    `/api/goals/${goalId}/ai/task-suggestions`,
    { method: 'POST', body },
  )
  return {
    suggestions: data,
    inputTruncated: metadata?.inputTruncated === true,
    droppedDuplicates: metadata?.droppedDuplicates === true,
  }
}

export type TaskSummary = {
  summary: string
  openQuestions: string[]
  nextSteps: string[]
}

export type SummaryResult = TaskSummary & {
  /** True when part of a long task was not sent. */
  inputTruncated: boolean
}

export async function requestTaskSummary(taskId: number): Promise<SummaryResult> {
  const { data, metadata } = await apiRequest<TaskSummary, { inputTruncated?: boolean }>(
    `/api/tasks/${taskId}/ai/summary`,
    { method: 'POST' },
  )
  return { ...data, inputTruncated: metadata?.inputTruncated === true }
}

function waitText(seconds: number) {
  if (seconds < 60) return seconds === 1 ? '1 second' : `${seconds} seconds`
  const minutes = Math.ceil(seconds / 60)
  if (minutes < 60) return minutes === 1 ? '1 minute' : `${minutes} minutes`
  const hours = Math.ceil(minutes / 60)
  return hours === 1 ? '1 hour' : `${hours} hours`
}

/** The message of the server. A refusal for too many requests also says how long to wait, when the server told. */
export function aiErrorMessage(error: Error): string {
  if (error instanceof ApiException && error.httpStatus === 429 && error.retryAfterSeconds !== undefined) {
    // One of the messages already carries the wait.
    if (/\bseconds?\b/.test(error.message)) return error.message
    return `${error.message} Try again in ${waitText(error.retryAfterSeconds)}.`
  }
  return error.message
}

/** Shown wherever the user starts an AI call. */
export const AI_PRIVACY_NOTE =
  'The text you ask the AI to work on is sent to the AI provider. Avoid personal data that you do not want to share.'
