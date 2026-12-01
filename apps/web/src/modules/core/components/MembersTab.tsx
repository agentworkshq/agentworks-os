import { type DataTableColumn, DataTable } from '@/components/DataTable'
import { InitialsAvatar } from '@/components/InitialsAvatar'
import { LoadError } from '@/components/LoadError'
import { Pagination } from '@/components/Pagination'
import { StatusBadge } from '@/components/StatusBadge'
import { usePageParam } from '@/lib/pageParam'
import type { Member } from '../api'
import { useMembers } from '../queries'
import { RoleBadge } from './RoleBadge'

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
    cell: (member) => <RoleBadge role={member.role} />,
  },
  {
    id: 'status',
    header: 'Status',
    cell: (member) => (
      <StatusBadge tone={member.active ? 'success' : 'neutral'}>{member.active ? 'Active' : 'Inactive'}</StatusBadge>
    ),
  },
]

export function MembersTab() {
  const { page, goToPage, useLastPageFallback } = usePageParam()
  const members = useMembers(page)
  const isPastEnd = useLastPageFallback(members.data?.metadata)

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
    </>
  )
}
