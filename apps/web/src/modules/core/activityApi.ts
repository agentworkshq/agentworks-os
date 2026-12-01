import { fetchPage } from '@/lib/api'

export type ActivityEntry = {
  id: number
  /** ISO-8601 instant in UTC. */
  createdOn: string
  /** For example MEMBER_REMOVED. */
  action: string
  detail: string | null
  userName: string | null
}

export const fetchActivity = (page: number, size: number, signal?: AbortSignal) =>
  fetchPage<ActivityEntry>('/api/activity', page, size, signal)

/** MEMBER_REMOVED as "Member removed". */
export function actionLabel(action: string) {
  const text = action.replaceAll('_', ' ').toLowerCase()
  return text.charAt(0).toUpperCase() + text.slice(1)
}
