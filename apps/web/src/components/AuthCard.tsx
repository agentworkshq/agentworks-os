import type { ReactNode } from 'react'
import { cn } from '@/lib/utils'

type AuthCardProps = {
  title: string
  subtitle?: string
  /** Shown above the title, for example a failed submission. */
  alert?: ReactNode
  footer?: ReactNode
  separatedFooter?: boolean
  children: ReactNode
}

export function AuthCard({ title, subtitle, alert, footer, separatedFooter, children }: AuthCardProps) {
  return (
    <div className="w-full rounded-lg border bg-card p-6 text-card-foreground shadow-card sm:p-9">
      {alert && <div className="mb-6">{alert}</div>}
      <div className="mb-6 text-center">
        <h1 className="text-headline-lg-mobile font-bold">{title}</h1>
        {subtitle && <p className="mt-1.5 text-body-md text-muted-foreground">{subtitle}</p>}
      </div>
      {children}
      {footer && (
        <p
          className={cn(
            'mt-6 text-center text-body-md text-muted-foreground',
            separatedFooter && 'border-t pt-5',
          )}
        >
          {footer}
        </p>
      )}
    </div>
  )
}
