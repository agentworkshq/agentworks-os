import { Terminal } from 'lucide-react'
import { cn } from '@/lib/utils'

/** The inverted mark is for dark surfaces such as the sidebar. */
/** The mark-only form keeps the name for assistive technology. */
export function Logo({ inverted, markOnly }: { inverted?: boolean; markOnly?: boolean }) {
  return (
    <span className="inline-flex items-center gap-2.5">
      <span
        className={cn(
          'flex size-7 items-center justify-center rounded-lg',
          inverted ? 'bg-sidebar-accent text-sidebar-accent-foreground' : 'bg-brand text-brand-foreground',
        )}
      >
        <Terminal aria-hidden className="size-4" />
      </span>
      <span
        className={cn(
          'text-headline-sm whitespace-nowrap',
          inverted ? 'text-sidebar-accent-foreground' : 'text-foreground',
          markOnly && 'sr-only',
        )}
      >
        AgentWorks OS
      </span>
    </span>
  )
}
