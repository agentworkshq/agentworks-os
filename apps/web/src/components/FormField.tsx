import { CircleAlert, Eye, EyeOff } from 'lucide-react'
import { type ComponentProps, type ReactNode, useId, useState } from 'react'
import { Input } from '@/components/ui/input'
import { Label } from '@/components/ui/label'
import { Textarea } from '@/components/ui/textarea'
import { cn } from '@/lib/utils'

type FormFieldProps = Omit<ComponentProps<typeof Input>, 'id' | 'value' | 'onChange'> & {
  label: string
  value: string
  onValueChange: (value: string) => void
  hint?: string
  /** A link or button shown at the end of the label row. */
  action?: ReactNode
  /** Message shown under the field. */
  error?: string
  /** Marks the field as wrong when the message is shown elsewhere. */
  invalid?: boolean
  /** Renders a text area. */
  multiline?: boolean
}

/** A labelled input. A password input gets a button that shows or hides the text. */
export function FormField({
  label,
  value,
  onValueChange,
  hint,
  action,
  error,
  invalid,
  multiline,
  type = 'text',
  className,
  ...inputProps
}: FormFieldProps) {
  const id = useId()
  const errorId = `${id}-error`
  const hintId = `${id}-hint`
  const [revealed, setRevealed] = useState(false)
  const isPassword = type === 'password'
  const hasError = Boolean(error)
  const sideNote = hasError ? 'Validation error' : hint
  const describedBy = hasError ? errorId : hint ? hintId : undefined

  return (
    <div>
      <div className="mb-1.5 flex items-center justify-between gap-2">
        <Label
          htmlFor={id}
          className={cn('text-label-sm font-semibold tracking-wider uppercase', hasError && 'text-destructive')}
        >
          {label}
        </Label>
        {sideNote && (
          <span
            id={hasError ? undefined : hintId}
            className={cn('text-label-sm font-normal', hasError ? 'text-destructive' : 'text-muted-foreground')}
          >
            {sideNote}
          </span>
        )}
        {action}
      </div>
      <div className="relative">
        {multiline ? (
          <Textarea
            {...(inputProps as ComponentProps<typeof Textarea>)}
            id={id}
            value={value}
            onChange={(event) => onValueChange(event.target.value)}
            aria-invalid={hasError || invalid || undefined}
            aria-describedby={describedBy}
            className={cn('max-h-48 min-h-24', hasError && 'pr-10', className)}
          />
        ) : (
          <Input
            {...inputProps}
            id={id}
            type={isPassword && revealed ? 'text' : type}
            value={value}
            onChange={(event) => onValueChange(event.target.value)}
            aria-invalid={hasError || invalid || undefined}
            aria-describedby={describedBy}
            className={cn(isPassword && 'pr-10', hasError && (isPassword ? 'pr-16' : 'pr-10'), className)}
          />
        )}
        <div className={cn('absolute right-2 flex items-center gap-1', multiline ? 'top-3' : 'inset-y-0')}>
          {hasError && <CircleAlert aria-hidden className="pointer-events-none mr-1 size-4 text-destructive" />}
          {isPassword && (
            <button
              type="button"
              onClick={() => setRevealed((current) => !current)}
              aria-label={`${revealed ? 'Hide' : 'Show'} ${label.toLowerCase()}`}
              className="rounded-sm p-1 text-muted-foreground outline-none hover:text-foreground focus-visible:ring-2 focus-visible:ring-ring"
            >
              {revealed ? <EyeOff aria-hidden className="size-4" /> : <Eye aria-hidden className="size-4" />}
            </button>
          )}
        </div>
      </div>
      {hasError && (
        <p id={errorId} role="alert" className="mt-1.5 flex items-start gap-1.5 text-label-sm text-destructive">
          <CircleAlert aria-hidden className="mt-px size-3.5 shrink-0" />
          <span>{error}</span>
        </p>
      )}
    </div>
  )
}
