import { Activity, CircleCheckBig, Flag, LayoutPanelLeft, Shapes, Users } from 'lucide-react'
import { Navigate, useLocation, useMatches } from 'react-router'
import { AppLayout } from '@/components/AppLayout'
import type { NavItem } from '@/components/Sidebar'
import { useCurrentUser, useLogout } from './auth'
import { roleLabels } from './roles'

const navItems = (isAdmin: boolean): NavItem[] => [
  { label: 'Dashboard', icon: LayoutPanelLeft, to: '/dashboard' },
  { label: 'My tasks', icon: CircleCheckBig, to: '/tasks/mine' },
  { label: 'My goals', icon: Flag, to: '/goals' },
  { label: 'Products', icon: Shapes, to: '/products' },
  { label: 'Members', icon: Users, to: '/members' },
  // Only administrators may read the activity.
  { label: 'Activity', icon: Activity, to: isAdmin ? '/activity' : undefined },
]

const disabledNavItems: NavItem[] = navItems(false).map(({ label, icon }) => ({ label, icon }))

export function CoreLayout() {
  const { data } = useCurrentUser()
  const logout = useLogout()
  const { pathname } = useLocation()
  const title = useMatches()
    .map((match) => (match.handle as { title?: string } | undefined)?.title)
    .findLast(Boolean)

  // The surrounding route guard only renders this layout for a logged-in user.
  if (!data) return null
  // Without an organization there is nothing to show anywhere but on the dashboard.
  if (!data.organization && pathname !== '/dashboard') return <Navigate to="/dashboard" replace />

  const role = data.role ? roleLabels[data.role] : 'No organization'

  return (
    <AppLayout
      title={title}
      navItems={data.organization ? navItems(data.role === 'ADMIN') : disabledNavItems}
      user={{ name: data.user.name, email: data.user.email, role }}
      onLogout={() => logout.mutate()}
      isLoggingOut={logout.isPending}
      error={logout.isError ? 'You could not be logged out. Please try again.' : undefined}
    />
  )
}
