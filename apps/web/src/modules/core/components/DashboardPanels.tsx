import { ArrowRight, type LucideIcon } from 'lucide-react'
import type { ReactNode } from 'react'
import { Link } from 'react-router'
import { InitialsAvatar } from '@/components/InitialsAvatar'
import { StatusBadge } from '@/components/StatusBadge'
import { Button } from '@/components/ui/button'
import { Skeleton } from '@/components/ui/skeleton'
import { formatRelative } from '@/lib/format'
import type { ProductWithTeams } from '@/modules/projects/api'
import type { ActivityEntry } from '../activityApi'
import type { Invite } from '../invitesApi'
import { ActionBadge } from './ActionBadge'
import { InviteStatusBadge } from './InviteStatusBadge'
import { RoleBadge } from './RoleBadge'

type SummaryCardProps = {
  label: string
  icon: LucideIcon
  to: string
  /** Undefined while the number loads. */
  value: number | undefined
}

/** One number of the summary, linking to the page that lists it. */
export function SummaryCard({ label, icon: Icon, to, value }: SummaryCardProps) {
  return (
    <Link
      to={to}
      className="flex flex-col gap-3 rounded-lg bg-card p-5 shadow-card outline-none transition-colors hover:bg-accent focus-visible:ring-2 focus-visible:ring-ring"
    >
      <div className="flex items-center justify-between gap-2">
        <span className="text-label-sm tracking-wider text-muted-foreground uppercase">{label}</span>
        <span className="flex size-9 items-center justify-center rounded-full bg-primary-soft text-primary">
          <Icon aria-hidden className="size-5" />
        </span>
      </div>
      {value === undefined ? (
        <Skeleton className="h-9 w-16" />
      ) : (
        <span className="text-headline-lg-mobile md:text-headline-lg">{value}</span>
      )}
    </Link>
  )
}

type PanelProps = {
  title: string
  description: string
  viewAll: string
  children: ReactNode
}

function Panel({ title, description, viewAll, children }: PanelProps) {
  return (
    <section className="rounded-lg bg-card p-5 shadow-card">
      <div className="mb-4 flex items-start justify-between gap-3">
        <div className="min-w-0">
          <h2 className="text-headline-sm">{title}</h2>
          <p className="text-body-sm text-muted-foreground">{description}</p>
        </div>
        <Link
          to={viewAll}
          className="flex shrink-0 items-center gap-1 rounded-sm text-label-md text-link outline-none hover:underline focus-visible:ring-2 focus-visible:ring-ring"
        >
          View all
          <ArrowRight aria-hidden className="size-4" />
        </Link>
      </div>
      {children}
    </section>
  )
}

function ListSkeleton() {
  return (
    <div aria-busy className="space-y-3">
      {[0, 1, 2].map((row) => (
        <Skeleton key={row} className="h-12 w-full" />
      ))}
    </div>
  )
}

function ListError({ message, onRetry }: { message: string; onRetry: () => void }) {
  return (
    <div role="alert" className="flex flex-wrap items-center gap-3 text-body-md text-muted-foreground">
      <span>{message}</span>
      <Button variant="outline" size="sm" onClick={onRetry}>
        Try again
      </Button>
    </div>
  )
}

type ListState = {
  isPending: boolean
  isError: boolean
  retry: () => void
}

export function ProductTreePanel({
  items,
  total,
  state,
}: {
  items: ProductWithTeams[] | undefined
  total: number | undefined
  state: ListState
}) {
  const description =
    total !== undefined && items && total > items.length
      ? `Showing ${items.length} of ${total} products`
      : 'The teams of each product'
  let body
  if (state.isError) body = <ListError message="Products could not be loaded." onRetry={state.retry} />
  else if (state.isPending || !items) body = <ListSkeleton />
  else {
    body = (
      <ul className="space-y-3">
        {items.map(({ product, teams }) => (
          <li key={product.id} className="rounded-lg bg-muted p-3">
            <div className="flex items-center justify-between gap-3">
              <Link
                to={`/products/${product.id}`}
                className="rounded-sm font-semibold wrap-anywhere text-foreground outline-none hover:text-link hover:underline focus-visible:ring-2 focus-visible:ring-ring"
              >
                {product.name}
              </Link>
              <StatusBadge>{teams.length === 1 ? '1 team' : `${teams.length} teams`}</StatusBadge>
            </div>
            {teams.length > 0 && (
              <ul className="mt-2 space-y-1 pl-3">
                {teams.map((team) => (
                  <li key={team.id} className="flex items-center gap-2 text-body-md text-muted-foreground">
                    <span aria-hidden className="size-1.5 shrink-0 rounded-full bg-border" />
                    <span className="wrap-anywhere">{team.name}</span>
                  </li>
                ))}
              </ul>
            )}
          </li>
        ))}
      </ul>
    )
  }
  return (
    <Panel title="Products and teams" description={description} viewAll="/products">
      {body}
    </Panel>
  )
}

export function RecentInvitesPanel({ invites, state }: { invites: Invite[] | undefined; state: ListState }) {
  let body
  if (state.isError) body = <ListError message="Invites could not be loaded." onRetry={state.retry} />
  else if (state.isPending || !invites) body = <ListSkeleton />
  else if (invites.length === 0) body = <p className="text-body-md text-muted-foreground">No invites yet.</p>
  else {
    body = (
      <ul className="divide-y">
        {invites.map((invite) => (
          <li key={invite.id} className="flex flex-wrap items-center justify-between gap-2 py-3 first:pt-0 last:pb-0">
            <div className="min-w-0">
              <p className="font-semibold wrap-anywhere text-foreground">{invite.email}</p>
              <p className="text-body-sm text-muted-foreground">
                <time dateTime={invite.createdOn}>{formatRelative(invite.createdOn)}</time>
              </p>
            </div>
            <div className="flex items-center gap-2">
              <RoleBadge role={invite.role} />
              <InviteStatusBadge status={invite.status} />
            </div>
          </li>
        ))}
      </ul>
    )
  }
  return (
    <Panel title="Recent invites" description="The latest invites sent" viewAll="/members?tab=invites">
      {body}
    </Panel>
  )
}

export function RecentActivityPanel({ entries, state }: { entries: ActivityEntry[] | undefined; state: ListState }) {
  let body
  if (state.isError) body = <ListError message="Activity could not be loaded." onRetry={state.retry} />
  else if (state.isPending || !entries) body = <ListSkeleton />
  else if (entries.length === 0) body = <p className="text-body-md text-muted-foreground">No activity yet.</p>
  else {
    body = (
      <ul className="divide-y">
        {entries.map((entry) => (
          <li key={entry.id} className="flex items-start gap-3 py-3 first:pt-0 last:pb-0">
            <InitialsAvatar name={entry.userName} />
            <div className="min-w-0 flex-1">
              <div className="flex flex-wrap items-center gap-2">
                <span className="font-semibold wrap-anywhere text-foreground">{entry.userName ?? 'Unknown user'}</span>
                <ActionBadge action={entry.action} />
              </div>
              {entry.detail && <p className="text-body-sm wrap-anywhere text-muted-foreground">{entry.detail}</p>}
            </div>
            <time dateTime={entry.createdOn} className="shrink-0 text-body-sm whitespace-nowrap text-muted-foreground">
              {formatRelative(entry.createdOn)}
            </time>
          </li>
        ))}
      </ul>
    )
  }
  return (
    <Panel title="Recent activity" description="The latest changes in your organization" viewAll="/activity">
      {body}
    </Panel>
  )
}
