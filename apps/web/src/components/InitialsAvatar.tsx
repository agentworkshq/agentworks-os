import { cn } from '@/lib/utils'

type InitialsAvatarProps = {
  /** Without a name a question mark is shown. */
  name: string | null
  className?: string
}

function initials(name: string | null) {
  const words = name?.trim().split(/\s+/).filter(Boolean) ?? []
  if (words.length === 0) return '?'
  const picked = words.length === 1 ? [words[0]] : [words[0], words[words.length - 1]]
  // Array.from keeps characters outside the basic plane whole.
  return picked.map((word) => Array.from(word)[0].toUpperCase()).join('')
}

/** Decorative: the name has to appear next to it. */
export function InitialsAvatar({ name, className }: InitialsAvatarProps) {
  return (
    <span
      aria-hidden
      className={cn(
        'flex size-9 shrink-0 items-center justify-center rounded-full bg-primary-soft text-label-sm font-semibold text-primary-soft-foreground ring-1 ring-border',
        className,
      )}
    >
      {initials(name)}
    </span>
  )
}
