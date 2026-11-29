import type { ReactNode } from 'react'
import { Logo } from '@/components/Logo'

type AuthLayoutProps = {
  badge?: ReactNode
  children: ReactNode
}

export function AuthLayout({ badge, children }: AuthLayoutProps) {
  return (
    <main className="flex min-h-svh flex-col items-center justify-center p-page sm:p-page-lg">
      <div className="flex w-full max-w-110 flex-col items-center">
        <div className="mb-7 flex flex-col items-center gap-3">
          <Logo />
          {badge}
        </div>
        {children}
      </div>
    </main>
  )
}
