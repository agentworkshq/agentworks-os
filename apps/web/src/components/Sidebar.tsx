import { ChevronLeft, ChevronRight, type LucideIcon } from 'lucide-react'
import type { ReactNode } from 'react'
import { NavLink } from 'react-router'
import { Logo } from '@/components/Logo'
import { Tooltip, TooltipContent, TooltipProvider, TooltipTrigger } from '@/components/ui/tooltip'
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
  /** The icon rail. Only the large-screen sidebar passes it. */
  collapsed?: boolean
  /** Shows the toggle at the bottom. Only the large-screen sidebar passes it. */
  onToggleCollapsed?: () => void
  /** The id of the element that the toggle expands and collapses. */
  controlsId?: string
  /** Wraps a trigger in the account menu. Used by the avatar of the icon rail. */
  renderAccountMenu?: (trigger: ReactNode) => ReactNode
}

const itemClasses =
  'flex h-9 w-full items-center rounded-r-lg border-l-[3px] border-transparent text-body-md whitespace-nowrap transition-colors duration-150'
const spacing = (collapsed: boolean) => (collapsed ? 'justify-center px-0' : 'gap-3 pr-4 pl-3.25')
const focusClasses = 'outline-none focus-ring [--ring:var(--sidebar-ring)]'

/** The label stays in the page, hidden from view, so that an icon-only item keeps its name. */
const labelClasses = (collapsed: boolean) => cn('truncate', collapsed && 'sr-only')

type RailTooltipProps = { label: string; collapsed: boolean; children: ReactNode }

/** The trigger stays mounted in both states, so that the focus stays where it is when the rail changes. */
function RailTooltip({ label, collapsed, children }: RailTooltipProps) {
  return (
    <Tooltip>
      <TooltipTrigger asChild>{children}</TooltipTrigger>
      {collapsed && <TooltipContent side="right">{label}</TooltipContent>}
    </Tooltip>
  )
}

export function Sidebar({
  items,
  userName,
  userRole,
  onNavigate,
  collapsed = false,
  onToggleCollapsed,
  controlsId,
  renderAccountMenu,
}: SidebarProps) {
  const avatar = <UserAvatar name={userName} />
  const accountTrigger = (
    <button
      type="button"
      aria-label="Account menu"
      className={cn('rounded-full', focusClasses)}
    >
      {avatar}
    </button>
  )

  return (
    <TooltipProvider>
      <div className="flex h-full flex-col overflow-hidden bg-sidebar text-sidebar-foreground">
        <div
          className={cn(
            'flex h-14 shrink-0 items-center border-b border-sidebar-border',
            collapsed ? 'justify-center' : 'px-4',
          )}
        >
          <Logo inverted markOnly={collapsed} />
        </div>
        <nav aria-label="Main" className="flex flex-1 flex-col gap-0.5 overflow-y-auto overflow-x-hidden py-3 pr-3">
          {items.map(({ label, icon: Icon, to }) =>
            to ? (
              <RailTooltip key={label} label={label} collapsed={collapsed}>
                <NavLink
                  to={to}
                  onClick={onNavigate}
                  // A plain string, because the tooltip trigger merges the class names of its child.
                  className={cn(
                    itemClasses,
                    spacing(collapsed),
                    focusClasses,
                    'not-aria-[current=page]:hover:bg-sidebar-hover not-aria-[current=page]:hover:text-sidebar-accent-foreground',
                    'aria-[current=page]:border-sidebar-primary aria-[current=page]:bg-sidebar-accent aria-[current=page]:font-medium aria-[current=page]:text-sidebar-accent-foreground',
                  )}
                >
                  <Icon aria-hidden className="size-4.5 shrink-0" />
                  <span className={labelClasses(collapsed)}>{label}</span>
                </NavLink>
              </RailTooltip>
            ) : (
              <RailTooltip key={label} label={label} collapsed={collapsed}>
                <span
                  role="link"
                  aria-disabled="true"
                  // Focusable in the rail, so that the tooltip can be read from the keyboard too.
                  tabIndex={collapsed ? 0 : undefined}
                  className={cn(itemClasses, spacing(collapsed), focusClasses, 'cursor-not-allowed opacity-50')}
                >
                  <Icon aria-hidden className="size-4.5 shrink-0" />
                  <span className={labelClasses(collapsed)}>{label}</span>
                </span>
              </RailTooltip>
            ),
          )}
        </nav>
        {onToggleCollapsed && (
          <div className="pr-3 pb-2">
            <RailTooltip label="Expand" collapsed={collapsed}>
              <button
                type="button"
                onClick={onToggleCollapsed}
                aria-label={collapsed ? 'Expand sidebar' : 'Collapse sidebar'}
                aria-expanded={!collapsed}
                aria-controls={controlsId}
                className={cn(
                  itemClasses,
                  spacing(collapsed),
                  focusClasses,
                  'hover:bg-sidebar-hover hover:text-sidebar-accent-foreground',
                )}
              >
                {collapsed ? (
                  <ChevronRight aria-hidden className="size-4.5 shrink-0" />
                ) : (
                  <ChevronLeft aria-hidden className="size-4.5 shrink-0" />
                )}
                <span className={labelClasses(collapsed)}>Collapse</span>
              </button>
            </RailTooltip>
          </div>
        )}
        <div
          className={cn(
            'flex items-center border-t border-sidebar-border py-3',
            collapsed ? 'justify-center' : 'gap-2.5 px-4',
          )}
        >
          {collapsed && renderAccountMenu ? renderAccountMenu(accountTrigger) : avatar}
          <div className={cn('min-w-0', collapsed && 'sr-only')}>
            <p className="truncate text-body-sm font-medium text-sidebar-accent-foreground">{userName}</p>
            <p className="truncate text-label-sm font-normal normal-case tracking-normal">{userRole}</p>
          </div>
        </div>
      </div>
    </TooltipProvider>
  )
}
