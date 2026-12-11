import { ChevronRight, Users } from 'lucide-react'
import { ActionMenu } from '@/components/ActionMenu'
import { InitialsAvatar } from '@/components/InitialsAvatar'
import { cn } from '@/lib/utils'
import type { Team } from '../api'

type TeamCardProps = {
  team: Team
  /** Null while it is not known. */
  leadName: string | null
  selected: boolean
  canManageMembers: boolean
  onOpen: () => void
  /** The menu is only shown when both actions are given. */
  onEdit?: () => void
  onDelete?: () => void
}

export function TeamCard({ team, leadName, selected, canManageMembers, onOpen, onEdit, onDelete }: TeamCardProps) {
  return (
    <li
      className={cn(
        'relative flex gap-3 rounded-card border border-l-[3px] border-l-transparent bg-card p-4 shadow-card transition-colors hover:bg-accent',
        selected && 'border-l-primary bg-accent',
      )}
    >
      <span className="flex size-8 shrink-0 items-center justify-center rounded-lg bg-primary-soft text-primary-soft-foreground">
        <Users aria-hidden className="size-4" />
      </span>
      <div className="min-w-0 flex-1 space-y-1.5">
        <div>
          <h3 className="text-headline-sm wrap-anywhere">{team.name}</h3>
          {team.description && (
            <p className="text-body-sm whitespace-pre-line wrap-anywhere text-muted-foreground">{team.description}</p>
          )}
        </div>
        <div className="flex items-center gap-2 text-body-sm text-muted-foreground">
          {team.leadUserId === null ? (
            <span>No lead</span>
          ) : (
            <>
              <InitialsAvatar name={leadName} className="size-5 text-caption" />
              <span className="min-w-0 wrap-anywhere">
                Lead: <span className="font-medium text-foreground">{leadName ?? '…'}</span>
              </span>
            </>
          )}
        </div>
        {/* Its click area covers the whole card. */}
        <button
          type="button"
          onClick={onOpen}
          className="flex items-center gap-1 text-label-md font-semibold text-link outline-none after:absolute after:inset-0 after:rounded-lg focus-visible:after:ring-2 focus-visible:after:ring-ring"
        >
          {canManageMembers ? 'Manage members' : 'View members'}
          <span className="sr-only"> of {team.name}</span>
          <ChevronRight aria-hidden className="size-4" />
        </button>
      </div>
      {onEdit && onDelete && (
        <ActionMenu label={`Actions for ${team.name}`} onEdit={onEdit} onDelete={onDelete} className="relative z-10" />
      )}
    </li>
  )
}
