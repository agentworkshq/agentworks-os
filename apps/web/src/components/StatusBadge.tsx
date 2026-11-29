import type { ReactNode } from 'react'
import { cn } from '@/lib/utils'

type StatusBadgeProps = {
  tone?: 'neutral' | 'active'
  dot?: boolean
  children: ReactNode
}

const tones = {
  neutral: 'bg-highlight text-muted-foreground',
  active: 'bg-primary-soft text-primary-soft-foreground',
}

export function StatusBadge({ tone = 'neutral', dot, children }: StatusBadgeProps) {
  return (
    <span
      className={cn(
        'inline-flex min-h-5.5 max-w-full items-center gap-1.5 rounded-full px-2.5 py-0.5 text-label-sm',
        tones[tone],
      )}
    >
      {dot && <span aria-hidden className="size-1.5 shrink-0 rounded-full bg-primary" />}
      <span className="truncate">{children}</span>
    </span>
  )
}
