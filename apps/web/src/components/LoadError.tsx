import { CircleAlert } from 'lucide-react'
import { EmptyState } from '@/components/EmptyState'
import { Button } from '@/components/ui/button'

type LoadErrorProps = {
  title: string
  error: Error
  onRetry: () => void
}

export function LoadError({ title, error, onRetry }: LoadErrorProps) {
  return (
    <div role="alert">
      <EmptyState icon={CircleAlert} title={title} description={error.message}>
        <Button variant="outline" onClick={onRetry}>
          Try again
        </Button>
      </EmptyState>
    </div>
  )
}
