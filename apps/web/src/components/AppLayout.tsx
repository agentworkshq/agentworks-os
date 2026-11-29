import { LogOut, Menu } from 'lucide-react'
import { useState } from 'react'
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
  const sidebar = (
    <Sidebar items={navItems} userName={user.name} userRole={user.role} onNavigate={() => setNavOpen(false)} />
  )

  return (
    <div className="min-h-svh md:pl-60">
      <aside className="fixed inset-y-0 left-0 hidden w-60 border-r border-sidebar-border md:block">
        {sidebar}
      </aside>

      <header className="sticky top-0 z-40 flex h-16 items-center gap-3 border-b border-border bg-card px-page md:px-page-lg">
        <Sheet open={navOpen} onOpenChange={setNavOpen}>
          <SheetTrigger asChild>
            <Button variant="ghost" size="icon-lg" className="md:hidden" aria-label="Open navigation">
              <Menu aria-hidden />
            </Button>
          </SheetTrigger>
          <SheetContent side="left" className="data-[side=left]:w-60">
            <SheetTitle className="sr-only">Navigation</SheetTitle>
            <SheetDescription className="sr-only">Links to the sections of the workspace.</SheetDescription>
            {sidebar}
          </SheetContent>
        </Sheet>

        <p className="min-w-0 flex-1 truncate text-headline-md">{title}</p>

        <DropdownMenu>
          <DropdownMenuTrigger
            aria-label="Account menu"
            className="rounded-full outline-none focus-visible:ring-2 focus-visible:ring-ring focus-visible:ring-offset-2"
          >
            <UserAvatar />
          </DropdownMenuTrigger>
          <DropdownMenuContent align="end" className="w-56">
            <DropdownMenuLabel>
              <p className="truncate text-body-md font-medium text-foreground">{user.name}</p>
              <p className="truncate text-label-sm font-normal text-muted-foreground">{user.email}</p>
            </DropdownMenuLabel>
            <DropdownMenuSeparator />
            <DropdownMenuItem disabled={isLoggingOut} onSelect={onLogout}>
              <LogOut aria-hidden />
              {isLoggingOut ? 'Logging out…' : 'Log out'}
            </DropdownMenuItem>
          </DropdownMenuContent>
        </DropdownMenu>
      </header>

      <main className="mx-auto w-full max-w-300 space-y-page p-page md:p-page-lg">
        {error && <FormAlert title={error} />}
        <Outlet />
      </main>
    </div>
  )
}
