import { LogOut, Menu } from 'lucide-react'
import { type ReactNode, useState } from 'react'
import { Outlet } from 'react-router'
import { FormAlert } from '@/components/FormAlert'
import { type NavItem, Sidebar } from '@/components/Sidebar'
import { Button } from '@/components/ui/button'
import {
  DropdownMenu,
  DropdownMenuContent,
  DropdownMenuItem,
  DropdownMenuLabel,
  DropdownMenuSeparator,
  DropdownMenuTrigger,
} from '@/components/ui/dropdown-menu'
import { Sheet, SheetContent, SheetDescription, SheetTitle, SheetTrigger } from '@/components/ui/sheet'
import { UserAvatar } from '@/components/UserAvatar'
import { useIsLargeScreen, useSidebarCollapsed } from '@/lib/sidebarState'
import { cn } from '@/lib/utils'

type AppLayoutProps = {
  title?: string
  navItems: NavItem[]
  user: { name: string; email: string; role: string }
  onLogout: () => void
  isLoggingOut?: boolean
  error?: string
}

/** The frame of the workspace: sidebar, top bar and the current page. */
export function AppLayout({ title, navItems, user, onLogout, isLoggingOut, error }: AppLayoutProps) {
  const [navOpen, setNavOpen] = useState(false)
  const [savedCollapsed, toggleCollapsed] = useSidebarCollapsed()
  const isLarge = useIsLargeScreen()
  // The saved choice only counts where the rail exists: from the lg breakpoint up.
  const collapsed = savedCollapsed && isLarge

  const accountMenu = (trigger: ReactNode, side?: 'right') => (
    <DropdownMenu>
      <DropdownMenuTrigger asChild>{trigger}</DropdownMenuTrigger>
      <DropdownMenuContent align="end" side={side} className="w-56">
        <DropdownMenuLabel>
          <p className="truncate text-body-md font-medium text-foreground">{user.name}</p>
          <p className="truncate text-label-sm font-normal text-muted-foreground">{user.email}</p>
          <p className="truncate text-label-sm font-normal text-muted-foreground">{user.role}</p>
        </DropdownMenuLabel>
        <DropdownMenuSeparator />
        <DropdownMenuItem disabled={isLoggingOut} onSelect={onLogout}>
          <LogOut aria-hidden />
          {isLoggingOut ? 'Logging out…' : 'Log out'}
        </DropdownMenuItem>
      </DropdownMenuContent>
    </DropdownMenu>
  )

  // The drawer is never collapsed, so it gets neither the rail nor the toggle.
  const drawerSidebar = (
    <Sidebar items={navItems} userName={user.name} userRole={user.role} onNavigate={() => setNavOpen(false)} />
  )

  return (
    <div
      className={cn(
        'min-h-svh transition-[padding] duration-200 motion-reduce:transition-none',
        collapsed ? 'md:pl-16' : 'md:pl-58',
      )}
    >
      <aside
        id="app-sidebar"
        className={cn(
          'fixed inset-y-0 left-0 hidden border-r border-sidebar-border transition-[width] duration-200 motion-reduce:transition-none md:block',
          collapsed ? 'w-16' : 'w-58',
        )}
      >
        <Sidebar
          items={navItems}
          userName={user.name}
          userRole={user.role}
          collapsed={collapsed}
          onToggleCollapsed={isLarge ? toggleCollapsed : undefined}
          controlsId="app-sidebar"
          renderAccountMenu={(trigger) => accountMenu(trigger, 'right')}
        />
      </aside>

      <header className="sticky top-0 z-40 flex h-14 items-center gap-3 border-b border-border bg-card px-page md:px-page-lg">
        <Sheet open={navOpen} onOpenChange={setNavOpen}>
          <SheetTrigger asChild>
            <Button variant="ghost" size="icon-lg" className="md:hidden" aria-label="Open navigation">
              <Menu aria-hidden />
            </Button>
          </SheetTrigger>
          <SheetContent side="left" className="data-[side=left]:w-58">
            <SheetTitle className="sr-only">Navigation</SheetTitle>
            <SheetDescription className="sr-only">Links to the sections of the workspace.</SheetDescription>
            {drawerSidebar}
          </SheetContent>
        </Sheet>

        <p className="min-w-0 flex-1 truncate text-headline-md">{title}</p>

        {accountMenu(
          <button
            type="button"
            aria-label="Account menu"
            className="rounded-full outline-none focus-ring"
          >
            <UserAvatar name={user.name} />
          </button>,
        )}
      </header>

      <main className="mx-auto w-full max-w-320 space-y-4 p-page md:p-page-lg">
        {error && <FormAlert title={error} />}
        <Outlet />
      </main>
    </div>
  )
}
