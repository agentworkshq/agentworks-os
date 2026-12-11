import type { LucideIcon } from 'lucide-react'
import type { ReactNode } from 'react'

type EmptyStateProps = {
  icon: LucideIcon
  title: string
  description?: string
  note?: string
  /** Actions. */
  children?: ReactNode
}

export function EmptyState({ icon: Icon, title, description, note, children }: EmptyStateProps) {
  return (
    <section className="flex flex-col items-center rounded-card border bg-card px-page-md py-10 text-center shadow-card">
      <span className="mb-3 flex size-10 items-center justify-center rounded-lg bg-primary-soft text-primary">
        <Icon aria-hidden className="size-5" />
      </span>
      <h2 className="text-headline-md">{title}</h2>
      {description && <p className="mt-1 max-w-md text-body-md text-muted-foreground">{description}</p>}
      {children && <div className="mt-5 flex flex-col items-center gap-3 sm:flex-row">{children}</div>}
      {note && <p className="mt-4 text-body-sm text-subtle-foreground">{note}</p>}
    </section>
  )
}
