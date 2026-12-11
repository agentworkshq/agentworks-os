import { StatusBadge } from '@/components/StatusBadge'
import { actionLabel } from '../activityApi'

function toneOf(action: string) {
  if (/REMOVED|REVOKED|DEACTIVATED|DELETED|FAILED/.test(action)) return 'danger'
  if (/ACCEPTED|REACTIVATED|SIGNUP/.test(action)) return 'success'
  if (/SENT|RESENT|CHANGED/.test(action)) return 'active'
  return 'neutral'
}

/** The muted form is for dense lists, where the badge should not compete with the name. */
export function ActionBadge({ action, muted }: { action: string; muted?: boolean }) {
  return <StatusBadge tone={muted ? 'neutral' : toneOf(action)}>{actionLabel(action)}</StatusBadge>
}
