import type { ReactNode } from 'react'

type PageHeaderProps = {
  /** The name of the page for assistive technology; the top bar shows the visible title. */
  title: string
  description?: string
  actions?: ReactNode
}

export function PageHeader({ title, description, actions }: PageHeaderProps) {
  return (
    <>
      <h1 className="sr-only">{title}</h1>
      {(description || actions) && (
        <div className="flex min-h-8 flex-wrap items-center justify-between gap-x-3 gap-y-2">
          {description && <p className="min-w-0 text-body-sm text-muted-foreground">{description}</p>}
          {actions && <div className="ml-auto flex items-center gap-2">{actions}</div>}
        </div>
      )}
    </>
  )
}
