import { useCurrentUser } from '@/modules/core/auth'
import type { Team } from './api'

/** What the logged-in user may change. This only decides what is shown: the API enforces it. */
export function usePermissions() {
  const { data } = useCurrentUser()
  const isAdmin = data?.role === 'ADMIN'

  return {
    /** Create, edit and delete products and teams. */
    canManageProjects: isAdmin,
    canManageMembers: (team: Team) => isAdmin || (data?.role === 'LEAD' && team.leadUserId === data.user.id),
  }
}
