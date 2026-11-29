import type { LucideIcon } from 'lucide-react'
import { NavLink } from 'react-router'
import { Logo } from '@/components/Logo'
import { UserAvatar } from '@/components/UserAvatar'
import { cn } from '@/lib/utils'

export type NavItem = {
  label: string
  icon: LucideIcon
  /** An item without a target is shown as disabled. */
  to?: string
}

type SidebarProps = {
  items: NavItem[]
  userName: string
  userRole: string
  onNavigate?: () => void
}

const itemClasses = 'flex items-center gap-3 rounded-r-lg border-l-4 border-transparent px-3 py-2.5 text-body-md'

export function Sidebar({ items, userName, userRole, onNavigate }: SidebarProps) {
  return (
    <div className="flex h-full flex-col bg-sidebar text-sidebar-foreground">
      <div className="flex h-16 shrink-0 items-center border-b border-sidebar-border px-page">
        <Logo />
      </div>
      <nav aria-label="Main" className="flex flex-1 flex-col gap-1 overflow-y-auto p-2 pt-4">
        {items.map(({ label, icon: Icon, to }) =>
          to ? (
            <NavLink
              key={label}
              to={to}
              onClick={onNavigate}
              className={({ isActive }) =>
                cn(
                  itemClasses,
                  'outline-none focus-visible:ring-2 focus-visible:ring-sidebar-ring',
                  isActive
                    ? 'border-sidebar-primary bg-sidebar-accent font-semibold text-sidebar-accent-foreground'
                    : 'hover:bg-accent hover:text-accent-foreground',
                )
              }
            >
              <Icon aria-hidden className="size-5" />
              {label}
            </NavLink>
          ) : (
            <span
              key={label}
              role="link"
              aria-disabled="true"
              className={cn(itemClasses, 'cursor-not-allowed opacity-50')}
            >
              <Icon aria-hidden className="size-5" />
              {label}
            </span>
          ),
        )}
      </nav>
      <div className="flex items-center gap-3 border-t border-sidebar-border p-page">
        <UserAvatar />
        <div className="min-w-0">
          <p className="truncate text-body-md font-medium text-foreground">{userName}</p>
          <p className="truncate text-label-sm font-normal">{userRole}</p>
        </div>
      </div>
    </div>
  )
}
