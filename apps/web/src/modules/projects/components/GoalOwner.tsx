import { InitialsAvatar } from '@/components/InitialsAvatar'
import { cn } from '@/lib/utils'
import { FORMER_MEMBER } from '../members'
import type { Goal } from '../goalsApi'

/** The owner of a goal with their initials. A goal without an owner says so. */
export function GoalOwner({ owner }: { owner: Goal['owner'] }) {
  if (!owner) return <span className="text-body-md text-subtle-foreground">No owner</span>
  return (
    <span className="inline-flex min-w-0 items-center gap-2">
      <InitialsAvatar name={owner.name} className={cn('size-6 text-caption', !owner.active && 'opacity-60')} />
      <span className={cn('truncate text-body-md', !owner.active && 'text-muted-foreground')}>
        {owner.name ?? FORMER_MEMBER}
        {!owner.active && owner.name && ' (inactive)'}
      </span>
    </span>
  )
}
