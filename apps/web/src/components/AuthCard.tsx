import type { ReactNode } from 'react'
import { cn } from '@/lib/utils'

type AuthCardProps = {
  title: string
  subtitle?: ReactNode
  /** Shown above the title, for example a failed submission. */
  alert?: ReactNode
  /** A decorative mark above the title. */
  icon?: ReactNode
  footer?: ReactNode
  separatedFooter?: boolean
  children?: ReactNode
}

export function AuthCard({ title, subtitle, alert, icon, footer, separatedFooter, children }: AuthCardProps) {
  return (
    <div className="w-full rounded-card border bg-card p-6 text-card-foreground shadow-card">
      {alert && <div className="mb-5">{alert}</div>}
      {icon && <div className="mb-5 flex justify-center">{icon}</div>}
      <div className="mb-5 text-center wrap-anywhere">
        <h1 className="text-headline-md">{title}</h1>
        {subtitle && <p className="mt-1 text-body-md text-muted-foreground">{subtitle}</p>}
      </div>
      {children}
      {footer && (
        <p
          className={cn(
            'mt-5 text-center text-body-md text-muted-foreground',
            separatedFooter && 'border-t pt-4',
          )}
        >
          {footer}
        </p>
      )}
    </div>
  )
}
