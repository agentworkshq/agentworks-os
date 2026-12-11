import type { ReactNode } from 'react'
import { Logo } from '@/components/Logo'

type AuthLayoutProps = {
  badge?: ReactNode
  children: ReactNode
}

export function AuthLayout({ badge, children }: AuthLayoutProps) {
  return (
    <div className="min-h-svh lg:grid lg:grid-cols-[minmax(0,2fr)_minmax(0,3fr)]">
      <aside aria-hidden className="hidden bg-sidebar p-8 lg:flex lg:items-start">
        <Logo inverted />
      </aside>
      <main className="flex min-h-svh flex-col items-center justify-center p-page sm:p-page-lg lg:min-h-0">
        <div className="flex w-full max-w-100 flex-col items-center">
          <div className="mb-5 flex flex-col items-center gap-3">
            <span className="lg:hidden">
              <Logo />
            </span>
            {badge}
          </div>
          {children}
        </div>
      </main>
    </div>
  )
}
