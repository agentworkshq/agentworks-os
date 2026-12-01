import { type ReactNode, useId } from 'react'
import { Label } from '@/components/ui/label'
import { Select, SelectContent, SelectTrigger, SelectValue } from '@/components/ui/select'
import { cn } from '@/lib/utils'

type SelectFieldProps = {
  label: string
  value: string
  onValueChange: (value: string) => void
  hint?: string
  /** Message shown under the field. */
  error?: string
  /** The options. */
  children: ReactNode
}

/** A labelled select. */
export function SelectField({ label, value, onValueChange, hint, error, children }: SelectFieldProps) {
  const id = useId()
  const errorId = `${id}-error`

  return (
    <div>
      <div className="mb-1.5 flex items-center justify-between gap-2">
        <Label
          htmlFor={id}
          className={cn('text-label-sm font-semibold tracking-wider uppercase', error && 'text-destructive')}
        >
          {label}
        </Label>
        {hint && <span className="text-label-sm font-normal text-muted-foreground">{hint}</span>}
      </div>
      <Select value={value} onValueChange={onValueChange}>
        <SelectTrigger
          id={id}
          className="w-full"
          aria-invalid={error ? true : undefined}
          aria-describedby={error ? errorId : undefined}
        >
          <SelectValue />
        </SelectTrigger>
        <SelectContent position="popper">{children}</SelectContent>
      </Select>
      {error && (
        <p id={errorId} role="alert" className="mt-1.5 text-label-sm text-destructive">
          {error}
        </p>
      )}
    </div>
  )
}
