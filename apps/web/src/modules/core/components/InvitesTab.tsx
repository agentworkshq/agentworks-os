import { Mail } from 'lucide-react'
import { type ReactNode, useState } from 'react'
import { ConfirmDialog } from '@/components/ConfirmDialog'
import { type DataTableColumn, DataTable } from '@/components/DataTable'
import { EmptyState } from '@/components/EmptyState'
import { LoadError } from '@/components/LoadError'
import { Pagination } from '@/components/Pagination'
import { StatusBadge } from '@/components/StatusBadge'
import { Button } from '@/components/ui/button'
import { formatDate } from '@/lib/format'
import { usePageParam } from '@/lib/pageParam'
import { useTeamOptions } from '@/modules/projects/queries'
import type { Invite, InviteStatus } from '../invitesApi'
import { useInvites, useResendInvite, useRevokeInvite } from '../queries'
import { RoleBadge } from './RoleBadge'

const statuses = {
  PENDING: { label: 'Pending', tone: 'active' },
  ACCEPTED: { label: 'Accepted', tone: 'success' },
  EXPIRED: { label: 'Expired', tone: 'neutral' },
  REVOKED: { label: 'Revoked', tone: 'danger' },
} as const satisfies Record<InviteStatus, object>

type InvitesTabProps = {
  /** The button that starts a new invite, offered while there is none. */
  inviteButton: ReactNode
}

export function InvitesTab({ inviteButton }: InvitesTabProps) {
  const { page, goToPage, useLastPageFallback } = usePageParam()
  const invites = useInvites(page)
  const isPastEnd = useLastPageFallback(invites.data?.metadata)
  const teams = useTeamOptions()
  const resend = useResendInvite()
  const revoke = useRevokeInvite()
  const [revoking, setRevoking] = useState<Invite | null>(null)

  const teamNames = new Map(teams.data?.flatMap((group) => group.teams.map((team) => [team.id, team.name])))

  const columns: DataTableColumn<Invite>[] = [
    {
      id: 'email',
      header: 'Email',
      className: 'w-full min-w-48 whitespace-normal',
      cell: (invite) => <span className="font-semibold wrap-anywhere text-foreground">{invite.email}</span>,
    },
    {
      id: 'role',
      header: 'Role',
      cell: (invite) => <RoleBadge role={invite.role} />,
    },
    {
      id: 'team',
      header: 'Team',
      className: 'hidden lg:table-cell',
      cell: (invite) => (invite.teamId === null ? undefined : teamNames.get(invite.teamId)) ?? '—',
    },
    {
      id: 'status',
      header: 'Status',
      cell: (invite) => (
        <StatusBadge tone={statuses[invite.status].tone}>{statuses[invite.status].label}</StatusBadge>
      ),
    },
    {
      id: 'sent',
      header: 'Sent',
      className: 'hidden md:table-cell',
      cell: (invite) => <time dateTime={invite.createdOn}>{formatDate(invite.createdOn)}</time>,
    },
    {
      id: 'expires',
      header: 'Expires',
      className: 'hidden md:table-cell',
      cell: (invite) => <time dateTime={invite.expiresAt}>{formatDate(invite.expiresAt)}</time>,
    },
    {
      id: 'actions',
      header: 'Actions',
      hideHeader: true,
      className: 'text-right',
      cell: (invite) => (
        <div className="flex justify-end gap-1">
          {(invite.status === 'PENDING' || invite.status === 'EXPIRED') && (
            <Button
              variant="link"
              size="sm"
              aria-label={`Resend the invite to ${invite.email}`}
              disabled={resend.isPending}
              onClick={() => resend.mutate(invite.id)}
            >
              Resend
            </Button>
          )}
          {invite.status === 'PENDING' && (
            <Button
              variant="destructive"
              size="sm"
              aria-label={`Revoke the invite to ${invite.email}`}
              onClick={() => setRevoking(invite)}
            >
              Revoke
            </Button>
          )}
        </div>
      ),
    },
  ]

  let content
  if (invites.isError) {
    content = (
      <LoadError title="Invites could not be loaded" error={invites.error} onRetry={() => void invites.refetch()} />
    )
  } else if (invites.data?.metadata.totalItems === 0 && !isPastEnd) {
    content = (
      <EmptyState icon={Mail} title="No invites yet" description="Invite people by email to join your organization.">
        {inviteButton}
      </EmptyState>
    )
  } else {
    content = (
      <>
        <DataTable
          columns={columns}
          rows={invites.data?.items ?? []}
          rowKey={(invite) => invite.id}
          loading={invites.isPending || isPastEnd}
        />
        {invites.data && <Pagination metadata={invites.data.metadata} onPageChange={goToPage} />}
      </>
    )
  }

  return (
    <>
      {content}
      {revoking && (
        <ConfirmDialog
          open
          onOpenChange={(open) => !open && setRevoking(null)}
          title="Revoke invite?"
          description={`The invite link sent to ${revoking.email} will stop working.`}
          confirmLabel="Revoke invite"
          destructive
          pending={revoke.isPending}
          onConfirm={() => revoke.mutate(revoking.id, { onSettled: () => setRevoking(null) })}
        />
      )}
    </>
  )
}
