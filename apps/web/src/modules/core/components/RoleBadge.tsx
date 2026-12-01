import { StatusBadge } from '@/components/StatusBadge'
import type { Role } from '../api'
import { roleLabels } from '../roles'

export function RoleBadge({ role }: { role: Role }) {
  return <StatusBadge tone={role === 'ADMIN' ? 'active' : 'neutral'}>{roleLabels[role]}</StatusBadge>
}
