import { ArrowRight, LoaderCircle } from 'lucide-react'
import type { ReactNode } from 'react'
import { Button } from '@/components/ui/button'

type SubmitButtonProps = {
  pending: boolean
  pendingLabel: string
  children: ReactNode
}

/** The full-width primary button of a form. */
export function SubmitButton({ pending, pendingLabel, children }: SubmitButtonProps) {
  return (
    <div className="pt-2">
      <Button type="submit" size="lg" className="w-full" disabled={pending}>
        {pending ? (
          <>
            <LoaderCircle aria-hidden className="animate-spin" />
            {pendingLabel}
          </>
        ) : (
          <>
            {children}
            <ArrowRight aria-hidden />
          </>
        )}
      </Button>
    </div>
  )
}
