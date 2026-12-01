import { Activity, ShieldAlert } from 'lucide-react'
import { type DataTableColumn, DataTable } from '@/components/DataTable'
import { EmptyState } from '@/components/EmptyState'
import { InitialsAvatar } from '@/components/InitialsAvatar'
import { LoadError } from '@/components/LoadError'
import { PageHeader } from '@/components/PageHeader'
import { Pagination } from '@/components/Pagination'
import { formatDateTime } from '@/lib/format'
import { usePageParam } from '@/lib/pageParam'
import type { ActivityEntry } from '../activityApi'
import { useCurrentUser } from '../auth'
import { ActionBadge } from '../components/ActionBadge'
import { useActivity } from '../queries'

const columns: DataTableColumn<ActivityEntry>[] = [
  {
    id: 'time',
    header: 'Time',
    className: 'whitespace-nowrap text-muted-foreground',
    cell: (entry) => <time dateTime={entry.createdOn}>{formatDateTime(entry.createdOn)}</time>,
  },
  {
    id: 'user',
    header: 'User',
    className: 'min-w-40 whitespace-normal',
    cell: (entry) => (
      <div className="flex items-center gap-3">
        <InitialsAvatar name={entry.userName} />
        <span className="font-medium wrap-anywhere text-foreground">{entry.userName ?? 'Unknown user'}</span>
      </div>
    ),
  },
  {
    id: 'action',
    header: 'Action',
    cell: (entry) => <ActionBadge action={entry.action} />,
  },
  {
    id: 'detail',
    header: 'Detail',
    className: 'hidden w-full min-w-60 whitespace-normal md:table-cell',
    cell: (entry) => <span className="wrap-anywhere">{entry.detail ?? '—'}</span>,
  },
]

export function ActivityPage() {
  const { data: me } = useCurrentUser()
  const isAdmin = me?.role === 'ADMIN'
  const { page, goToPage, useLastPageFallback } = usePageParam()
  const activity = useActivity(page, isAdmin)
  const isPastEnd = useLastPageFallback(activity.data?.metadata)

  if (!isAdmin) {
    return (
      <div className="space-y-page-md">
        <PageHeader title="Activity" />
        <EmptyState
          icon={ShieldAlert}
          title="You are not allowed to see this page"
          description="Only administrators can read the activity of the organization."
        />
      </div>
    )
  }

  let content
  if (activity.isError) {
    content = (
      <LoadError title="Activity could not be loaded" error={activity.error} onRetry={() => void activity.refetch()} />
    )
  } else if (activity.data?.metadata.totalItems === 0 && !isPastEnd) {
    content = (
      <EmptyState
        icon={Activity}
        title="No activity yet"
        description="Changes to members and invites appear here."
      />
    )
  } else {
    content = (
      <>
        <DataTable
          columns={columns}
          rows={activity.data?.items ?? []}
          rowKey={(entry) => entry.id}
          loading={activity.isPending || isPastEnd}
        />
        {activity.data && <Pagination metadata={activity.data.metadata} onPageChange={goToPage} />}
      </>
    )
  }

  return (
    <div className="space-y-page-md">
      <PageHeader title="Activity" description="What happened in your organization, newest first." />
      {content}
    </div>
  )
}
