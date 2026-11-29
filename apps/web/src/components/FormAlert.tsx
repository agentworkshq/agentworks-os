import { CircleAlert } from 'lucide-react'

type FormAlertProps = {
  title: string
  description?: string
}

/** Banner for a problem that does not belong to a single field. */
export function FormAlert({ title, description }: FormAlertProps) {
  return (
    <div role="alert" className="flex items-start gap-3 rounded-lg bg-destructive-surface/30 p-3.5">
      <CircleAlert aria-hidden className="mt-0.5 size-5 shrink-0 text-destructive" />
      <div className="min-w-0">
        <p className="text-label-md font-semibold text-destructive-surface-foreground">{title}</p>
        {description && <p className="mt-0.5 text-body-sm text-destructive">{description}</p>}
      </div>
    </div>
  )
}
