import { User } from 'lucide-react'

export function UserAvatar() {
  return (
    <span className="flex size-10 shrink-0 items-center justify-center rounded-full bg-primary text-primary-foreground">
      <User aria-hidden className="size-5" />
    </span>
  )
}
