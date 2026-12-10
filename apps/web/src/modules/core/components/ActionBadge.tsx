import { StatusBadge } from '@/components/StatusBadge'
import { actionLabel } from '../activityApi'

function toneOf(action: string) {
  if (/REMOVED|REVOKED|DEACTIVATED|DELETED|FAILED/.test(action)) return 'danger'
  if (/ACCEPTED|REACTIVATED|SIGNUP/.test(action)) return 'success'
  if (/SENT|RESENT|CHANGED/.test(action)) return 'active'
  return 'neutral'
}

export function ActionBadge({ action }: { action: string }) {
  return <StatusBadge tone={toneOf(action)}>{actionLabel(action)}</StatusBadge>
}
