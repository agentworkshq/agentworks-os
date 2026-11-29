import { Terminal } from 'lucide-react'

export function Logo() {
  return (
    <span className="inline-flex items-center gap-2.5">
      <span className="flex size-6 items-center justify-center rounded-md bg-brand text-brand-foreground">
        <Terminal aria-hidden className="size-3.5" />
      </span>
      <span className="text-headline-sm text-foreground">AgentWorks OS</span>
    </span>
  )
}
