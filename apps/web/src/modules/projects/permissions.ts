import { useCurrentUser } from '@/modules/core/auth'
import type { Team } from './api'
import type { Task } from './tasksApi'

/** What the logged-in user may change. This only decides what is shown: the API enforces it. */
export function usePermissions() {
  const { data } = useCurrentUser()
  const isAdmin = data?.role === 'ADMIN'

  return {
    /** Create, edit and delete products and teams. */
    canManageProjects: isAdmin,
    /** Create, edit and delete goals: administrators and leads. Members only link the tasks they may edit. */
    canManageGoals: isAdmin || data?.role === 'LEAD',
    canManageMembers: (team: Team) => isAdmin || (data?.role === 'LEAD' && team.leadUserId === data.user.id),
  }
}

/** What the logged-in user may do with tasks. This only decides what is shown: the API enforces it. */
export function useTaskPermissions() {
  const { data } = useCurrentUser()
  const userId = data?.user.id
  const managesAll = data?.role === 'ADMIN' || data?.role === 'LEAD'

  return {
    userId,
    managesAll,
    /** Edit and move: everyone with a task of their own, and administrators and leads for all tasks. */
    canEdit: (task: Pick<Task, 'assignee' | 'reporter'>) =>
      managesAll || (userId !== undefined && (task.assignee?.id === userId || task.reporter.id === userId)),
    canDelete: managesAll,
  }
}
