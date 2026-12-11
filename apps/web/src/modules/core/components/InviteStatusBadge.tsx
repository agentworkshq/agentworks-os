import { StatusBadge } from '@/components/StatusBadge'
import type { InviteStatus } from '../invitesApi'

const statuses = {
  PENDING: { label: 'Pending', tone: 'warning' },
  ACCEPTED: { label: 'Accepted', tone: 'success' },
  EXPIRED: { label: 'Expired', tone: 'neutral' },
  REVOKED: { label: 'Revoked', tone: 'danger' },
} as const satisfies Record<InviteStatus, object>

export function InviteStatusBadge({ status }: { status: InviteStatus }) {
  return <StatusBadge tone={statuses[status].tone}>{statuses[status].label}</StatusBadge>
}
