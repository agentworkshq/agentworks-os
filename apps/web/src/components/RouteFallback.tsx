import { LoaderCircle } from 'lucide-react'

export function RouteFallback() {
  return (
    <div role="status" className="flex min-h-[50svh] items-center justify-center">
      <LoaderCircle aria-hidden className="size-6 animate-spin text-primary" />
      <span className="sr-only">Loading…</span>
    </div>
  )
}
