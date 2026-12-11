import type { ReactNode } from 'react'
import { cn } from '@/lib/utils'

type StatusBadgeProps = {
  tone?: 'neutral' | 'muted' | 'primary' | 'active' | 'success' | 'warning' | 'danger'
  dot?: boolean
  children: ReactNode
}

const tones = {
  neutral: 'bg-muted text-secondary-foreground',
  muted: 'bg-muted text-muted-foreground',
  primary: 'bg-primary-soft text-primary-soft-foreground',
  active: 'bg-info-surface text-info-surface-foreground',
  warning: 'bg-warning-surface text-warning-surface-foreground',
  success: 'bg-success-surface text-success-surface-foreground',
  danger: 'bg-destructive-surface text-destructive-surface-foreground',
}

export function StatusBadge({ tone = 'neutral', dot, children }: StatusBadgeProps) {
  return (
    <span
      className={cn(
        'inline-flex min-h-5 max-w-full items-center gap-1.5 rounded-full px-2 py-px text-label-sm tracking-normal',
        tones[tone],
      )}
    >
      {dot && <span aria-hidden className="size-1.5 shrink-0 rounded-full bg-current" />}
      <span className="truncate">{children}</span>
    </span>
  )
}
