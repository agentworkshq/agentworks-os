import { useState } from 'react'
import { ConfirmDialog } from '@/components/ConfirmDialog'
import { type DataTableColumn, DataTable } from '@/components/DataTable'
import { InitialsAvatar } from '@/components/InitialsAvatar'
import { LoadError } from '@/components/LoadError'
import { Pagination } from '@/components/Pagination'
import { StatusBadge } from '@/components/StatusBadge'
import { Button } from '@/components/ui/button'
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select'
import { usePageParam } from '@/lib/pageParam'
import type { Member, Role } from '../api'
import { useCurrentUser } from '../auth'
import { useChangeMemberRole, useChangeMemberStatus, useMembers, useRemoveMember } from '../queries'
import { roleLabels } from '../roles'
import { RoleBadge } from './RoleBadge'

const roles = Object.keys(roleLabels) as Role[]

export function MembersTab() {
  const { data: me } = useCurrentUser()
  const { page, goToPage, useLastPageFallback } = usePageParam()
  const members = useMembers(page)
  const isPastEnd = useLastPageFallback(members.data?.metadata)
  const changeRole = useChangeMemberRole()
  const changeStatus = useChangeMemberStatus()
  const remove = useRemoveMember()
  const [removing, setRemoving] = useState<Member | null>(null)

  // This only decides what is shown: the API enforces who may change what.
  const isAdmin = me?.role === 'ADMIN'
  // Nobody may act on their own membership.
  const canChange = (member: Member) => isAdmin && member.userId !== me?.user.id

  const columns: DataTableColumn<Member>[] = [
    {
      id: 'name',
      header: 'Name',
      className: 'min-w-48 whitespace-normal',
      cell: (member) => (
        <div className="flex items-center gap-3">
          <InitialsAvatar name={member.name} />
          <div className="min-w-0 wrap-anywhere">
            <p className="font-semibold text-foreground">{member.name}</p>
            {/* Narrow screens have no column of its own for the address. */}
            <p className="text-body-sm text-muted-foreground md:hidden">{member.email}</p>
          </div>
        </div>
      ),
    },
    {
      id: 'email',
      header: 'Email',
      className: 'hidden w-full whitespace-normal md:table-cell',
      cell: (member) => <span className="wrap-anywhere text-muted-foreground">{member.email}</span>,
    },
    {
      id: 'role',
      header: 'Role',
      cell: (member) =>
        canChange(member) ? (
          <Select value={member.role} onValueChange={(role) => changeRole.mutate({ userId: member.userId, role: role as Role })}>
            <SelectTrigger size="sm" className="w-28" aria-label={`Role of ${member.name}`}>
              <SelectValue />
            </SelectTrigger>
            <SelectContent position="popper">
              {roles.map((role) => (
                <SelectItem key={role} value={role}>
                  {roleLabels[role]}
                </SelectItem>
              ))}
            </SelectContent>
          </Select>
        ) : (
          <RoleBadge role={member.role} />
        ),
    },
    {
      id: 'status',
      header: 'Status',
      cell: (member) => (
        <StatusBadge tone={member.active ? 'success' : 'neutral'}>{member.active ? 'Active' : 'Inactive'}</StatusBadge>
      ),
    },
  ]
  if (isAdmin) {
    columns.push({
      id: 'actions',
      header: 'Actions',
      hideHeader: true,
      className: 'text-right',
      cell: (member) => {
        if (!canChange(member)) return null
        const statusPending = changeStatus.isPending && changeStatus.variables.userId === member.userId
        return (
          <div className="flex justify-end gap-1">
            <Button
              variant="link"
              size="sm"
              aria-label={`${member.active ? 'Deactivate' : 'Reactivate'} ${member.name}`}
              disabled={statusPending}
              onClick={() => changeStatus.mutate({ userId: member.userId, active: !member.active })}
            >
              {member.active ? 'Deactivate' : 'Reactivate'}
            </Button>
            <Button
              variant="destructive"
              size="sm"
              aria-label={`Remove ${member.name}`}
              onClick={() => setRemoving(member)}
            >
              Remove
            </Button>
          </div>
        )
      },
    })
  }

  if (members.isError) {
    return (
      <LoadError title="Members could not be loaded" error={members.error} onRetry={() => void members.refetch()} />
    )
  }

  return (
    <>
      <DataTable
        columns={columns}
        rows={members.data?.items ?? []}
        rowKey={(member) => member.userId}
        loading={members.isPending || isPastEnd}
      />
      {members.data && <Pagination metadata={members.data.metadata} onPageChange={goToPage} />}
      {removing && (
        <ConfirmDialog
          open
          onOpenChange={(open) => !open && setRemoving(null)}
          title="Remove member?"
          description={`${removing.name} will lose access to the organization.`}
          confirmLabel="Remove member"
          destructive
          pending={remove.isPending}
          onConfirm={() => remove.mutate(removing.userId, { onSettled: () => setRemoving(null) })}
        />
      )}
    </>
  )
}
