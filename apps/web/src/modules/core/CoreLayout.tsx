import { Activity, LayoutPanelLeft, Shapes, Users } from 'lucide-react'
import { useMatches } from 'react-router'
import { AppLayout } from '@/components/AppLayout'
import type { NavItem } from '@/components/Sidebar'
import type { Role } from './api'
import { useCurrentUser, useLogout } from './auth'

const navItems: NavItem[] = [
  { label: 'Dashboard', icon: LayoutPanelLeft, to: '/dashboard' },
  { label: 'Products', icon: Shapes, to: '/products' },
  { label: 'Members', icon: Users },
  { label: 'Activity', icon: Activity },
]

const roleLabels: Record<Role, string> = {
  ADMIN: 'Admin',
  LEAD: 'Lead',
  MEMBER: 'Member',
}

export function CoreLayout() {
  const { data } = useCurrentUser()
  const logout = useLogout()
  const title = useMatches()
    .map((match) => (match.handle as { title?: string } | undefined)?.title)
    .findLast(Boolean)

  // The surrounding route guard only renders this layout for a logged-in user.
  if (!data) return null

  return (
    <AppLayout
      title={title}
      navItems={navItems}
      user={{ name: data.user.name, email: data.user.email, role: roleLabels[data.role] }}
      onLogout={() => logout.mutate()}
      isLoggingOut={logout.isPending}
      error={logout.isError ? 'You could not be logged out. Please try again.' : undefined}
    />
  )
}
