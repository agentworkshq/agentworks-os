import { LoaderCircle, Trash2 } from 'lucide-react'
import { useState } from 'react'
import { InitialsAvatar } from '@/components/InitialsAvatar'
import { LoadError } from '@/components/LoadError'
import { StatusBadge } from '@/components/StatusBadge'
import { Button } from '@/components/ui/button'
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select'
import { Sheet, SheetContent, SheetDescription, SheetHeader, SheetTitle } from '@/components/ui/sheet'
import { Skeleton } from '@/components/ui/skeleton'
import type { Team, TeamMember } from '../api'
import { FORMER_MEMBER, roleLabels } from '../members'
import { useAddTeamMember, useOrgMembers, useRemoveTeamMember, useTeamMembers } from '../queries'

type TeamMembersPanelProps = {
  team: Team
  canManage: boolean
  onClose: () => void
}

/** The right-side panel of one team. It is open for as long as it is rendered. */
export function TeamMembersPanel({ team, canManage, onClose }: TeamMembersPanelProps) {
  const members = useTeamMembers(team.id)
  const count = members.data?.length

  return (
    <Sheet open onOpenChange={(open) => !open && onClose()}>
      <SheetContent className="gap-0 shadow-modal data-[side=right]:w-full data-[side=right]:sm:max-w-md">
        <SheetHeader className="p-5 pr-12">
          <SheetTitle className="text-headline-md">Team members</SheetTitle>
          <SheetDescription className="text-body-md wrap-anywhere">
            {team.name}
            {count !== undefined && ` · ${count} ${count === 1 ? 'member' : 'members'}`}
          </SheetDescription>
        </SheetHeader>

        {canManage && members.data && <AddMember teamId={team.id} current={members.data} />}

        <div className="min-h-0 flex-1 overflow-y-auto p-5">
          {members.isError ? (
            <LoadError
              title="Members could not be loaded"
              error={members.error}
              onRetry={() => void members.refetch()}
            />
          ) : !members.data ? (
            <div role="status" className="space-y-3">
              <span className="sr-only">Loading members…</span>
              {[0, 1, 2].map((placeholder) => (
                <Skeleton key={placeholder} className="h-12 w-full" />
              ))}
            </div>
          ) : members.data.length === 0 ? (
            <p className="text-body-md text-muted-foreground">This team has no members yet.</p>
          ) : (
            <ul className="space-y-1">
              {members.data.map((member) => (
                <MemberRow key={member.id} team={team} member={member} canRemove={canManage} />
              ))}
            </ul>
          )}
        </div>
      </SheetContent>
    </Sheet>
  )
}

function AddMember({ teamId, current }: { teamId: number; current: TeamMember[] }) {
  const [userId, setUserId] = useState('')
  const orgMembers = useOrgMembers()
  const add = useAddTeamMember(teamId)
  const taken = new Set(current.map((member) => member.userId))
  const candidates = orgMembers.data?.items.filter((member) => !taken.has(member.id)) ?? []
  // A choice that has meanwhile joined the team or left the organization no longer counts.
  const selected = candidates.some((member) => member.id.toString() === userId) ? userId : ''

  let placeholder = 'Select a member to add'
  if (orgMembers.isPending) placeholder = 'Loading members…'
  else if (orgMembers.data && candidates.length === 0) placeholder = 'Everyone is already on this team'

  return (
    <div className="px-5 pb-1">
      <div className="flex gap-2">
        <Select value={selected} onValueChange={setUserId} disabled={candidates.length === 0}>
          <SelectTrigger aria-label="Add member" className="min-w-0 flex-1">
            <SelectValue placeholder={placeholder} />
          </SelectTrigger>
          <SelectContent position="popper">
            {candidates.map((member) => (
              <SelectItem key={member.id} value={member.id.toString()}>
                {member.name} ({member.email})
              </SelectItem>
            ))}
          </SelectContent>
        </Select>
        <Button
          size="lg"
          disabled={!selected || add.isPending}
          onClick={() => add.mutate(Number(selected), { onSuccess: () => setUserId('') })}
        >
          {add.isPending && <LoaderCircle aria-hidden className="animate-spin" />}
          Add
        </Button>
      </div>
      {orgMembers.isError && (
        <p role="alert" className="mt-1.5 text-label-sm text-destructive">
          The members could not be loaded. {orgMembers.error.message}
        </p>
      )}
    </div>
  )
}

function MemberRow({ team, member, canRemove }: { team: Team; member: TeamMember; canRemove: boolean }) {
  const remove = useRemoveTeamMember(team.id)
  const name = member.userName ?? FORMER_MEMBER
  const isTeamLead = member.userId === team.leadUserId

  return (
    <li className="flex min-h-12 items-center gap-3 rounded-lg px-2 py-1.5 transition-colors hover:bg-accent">
      <InitialsAvatar name={member.userName} />
      <div className="min-w-0 flex-1">
        <div className="flex flex-wrap items-center gap-x-2">
          <p className="text-body-md font-medium wrap-anywhere">{name}</p>
          <StatusBadge tone={isTeamLead ? 'active' : 'neutral'}>
            {isTeamLead ? 'Team lead' : roleLabels[member.role]}
          </StatusBadge>
        </div>
        {member.userEmail && <p className="truncate text-body-sm text-muted-foreground">{member.userEmail}</p>}
      </div>
      {canRemove && (
        <Button
          variant="ghost"
          size="icon"
          aria-label={`Remove ${name}`}
          disabled={remove.isPending}
          onClick={() => remove.mutate(member.userId)}
        >
          {remove.isPending ? (
            <LoaderCircle aria-hidden className="animate-spin" />
          ) : (
            <Trash2 aria-hidden />
          )}
        </Button>
      )}
    </li>
  )
}
