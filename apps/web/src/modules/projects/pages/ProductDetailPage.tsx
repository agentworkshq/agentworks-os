import { FolderOpen, Plus, SearchX, Users } from 'lucide-react'
import { useState } from 'react'
import { Link, useNavigate, useParams, useSearchParams } from 'react-router'
import { ActionMenu } from '@/components/ActionMenu'
import { ConfirmDialog } from '@/components/ConfirmDialog'
import { EmptyState } from '@/components/EmptyState'
import { LoadError } from '@/components/LoadError'
import { PageHeader } from '@/components/PageHeader'
import { Pagination } from '@/components/Pagination'
import {
  Breadcrumb,
  BreadcrumbItem,
  BreadcrumbLink,
  BreadcrumbList,
  BreadcrumbPage,
  BreadcrumbSeparator,
} from '@/components/ui/breadcrumb'
import { Button } from '@/components/ui/button'
import { Skeleton } from '@/components/ui/skeleton'
import { Tabs, TabsContent, TabsList, TabsTrigger } from '@/components/ui/tabs'
import type { Product, Team } from '../api'
import { GoalsTab } from '../components/GoalsTab'
import { DeleteProductDialog } from '../components/DeleteProductDialog'
import { NewTaskDialog } from '../components/NewTaskDialog'
import { ProductDialog } from '../components/ProductDialog'
import { TeamCard } from '../components/TeamCard'
import { TeamDialog } from '../components/TeamDialog'
import { TaskBoard } from '../components/TaskBoard'
import { TaskListTab } from '../components/TaskListTab'
import { TaskPanel } from '../components/TaskPanel'
import { TeamMembersPanel } from '../components/TeamMembersPanel'
import { memberName } from '../members'
import { usePermissions } from '../permissions'
import { isNotFound, useDeleteTeam, useOrgMembers, useProduct, useTeams } from '../queries'
import type { TaskStatus } from '../tasksApi'

export function ProductDetailPage() {
  const { id } = useParams()
  const productId = Number(id)
  // Anything but a positive whole number cannot name a product.
  if (!/^[1-9]\d*$/.test(id ?? '') || !Number.isSafeInteger(productId)) return <ProductNotFound />
  // The key resets the open dialogs and the page number when another product is shown.
  return <ProductDetail key={productId} productId={productId} />
}

function ProductNotFound() {
  return (
    <EmptyState
      icon={SearchX}
      title="Product not found"
      description="It may have been deleted, or the address is wrong."
    >
      <Button asChild variant="outline">
        <Link to="/products">Back to products</Link>
      </Button>
    </EmptyState>
  )
}

function ProductDetail({ productId }: { productId: number }) {
  const product = useProduct(productId)

  // Checked first: a product deleted elsewhere is still cached when the reload fails.
  if (isNotFound(product.error)) return <ProductNotFound />
  if (product.data) return <ProductContent product={product.data} />
  if (product.isError) {
    return (
      <LoadError
        title="The product could not be loaded"
        error={product.error}
        onRetry={() => void product.refetch()}
      />
    )
  }
  return (
    <div role="status" className="space-y-4">
      <span className="sr-only">Loading product…</span>
      <Skeleton className="h-5 w-48" />
      <Skeleton className="h-8 w-80 max-w-full" />
      <Skeleton className="h-24 w-full" />
    </div>
  )
}

const TABS = ['board', 'list', 'goals', 'teams'] as const
type Tab = (typeof TABS)[number]

const parseTab = (value: string | null): Tab => TABS.find((tab) => tab === value) ?? 'board'
const parseTaskId = (value: string | null) => (value && /^[1-9]\d{0,14}$/.test(value) ? Number(value) : null)

function ProductContent({ product }: { product: Product }) {
  const [dialog, setDialog] = useState<'editProduct' | 'deleteProduct' | null>(null)
  const [newTask, setNewTask] = useState<TaskStatus | null>(null)
  const [searchParams, setSearchParams] = useSearchParams()
  const navigate = useNavigate()
  const { canManageProjects } = usePermissions()
  const tab = parseTab(searchParams.get('tab'))
  const openTaskId = parseTaskId(searchParams.get('task'))
  const close = () => setDialog(null)

  // Another tab starts with its own filters and page.
  const changeTab = (next: string) => setSearchParams({ tab: next })

  function openTask(id: number | null) {
    setSearchParams(
      (current) => {
        const params = new URLSearchParams(current)
        if (id === null) params.delete('task')
        else params.set('task', String(id))
        return params
      },
      { replace: id === null },
    )
  }

  return (
    <div className="space-y-4">
      <div className="space-y-2">
        <Breadcrumb>
          <BreadcrumbList className="text-body-md">
            <BreadcrumbItem>
              <FolderOpen aria-hidden className="size-4" />
              <BreadcrumbLink asChild>
                <Link to="/products">Products</Link>
              </BreadcrumbLink>
            </BreadcrumbItem>
            <BreadcrumbSeparator>/</BreadcrumbSeparator>
            <BreadcrumbItem className="min-w-0">
              <BreadcrumbPage className="font-medium wrap-anywhere">{product.name}</BreadcrumbPage>
            </BreadcrumbItem>
          </BreadcrumbList>
        </Breadcrumb>
        <PageHeader
          title={product.name}
          description={product.description ?? undefined}
          actions={
            canManageProjects && (
              <ActionMenu
                label={`Actions for ${product.name}`}
                onEdit={() => setDialog('editProduct')}
                onDelete={() => setDialog('deleteProduct')}
              />
            )
          }
        />
      </div>

      <Tabs value={tab} onValueChange={changeTab} className="gap-4">
        <TabsList aria-label="Views of the product">
          <TabsTrigger value="board">Board</TabsTrigger>
          <TabsTrigger value="list">List</TabsTrigger>
          <TabsTrigger value="goals">Goals</TabsTrigger>
          <TabsTrigger value="teams">Teams</TabsTrigger>
        </TabsList>
        <TabsContent value="board">
          <TaskBoard
            productId={product.id}
            onOpenTask={openTask}
            onAddTask={setNewTask}
            action={<NewTaskButton onClick={() => setNewTask('TODO')} />}
          />
        </TabsContent>
        <TabsContent value="list">
          <TaskListTab productId={product.id} onOpenTask={openTask} onNewTask={() => setNewTask('TODO')} />
        </TabsContent>
        <TabsContent value="goals">
          <GoalsTab productId={product.id} />
        </TabsContent>
        <TabsContent value="teams">
          <TeamsTab product={product} />
        </TabsContent>
      </Tabs>

      {openTaskId !== null && <TaskPanel taskId={openTaskId} onClose={() => openTask(null)} />}
      {newTask && <NewTaskDialog productId={product.id} status={newTask} onClose={() => setNewTask(null)} />}

      {dialog === 'editProduct' && <ProductDialog product={product} onClose={close} />}
      {dialog === 'deleteProduct' && (
        <DeleteProductDialog
          product={product}
          onDeleted={() => void navigate('/products', { replace: true })}
          onClose={close}
        />
      )}
    </div>
  )
}

function NewTaskButton({ onClick }: { onClick: () => void }) {
  return (
    <Button size="lg" onClick={onClick}>
      <Plus aria-hidden />
      New task
    </Button>
  )
}

type TeamDialogState =
  | { kind: 'createTeam' }
  | { kind: 'editTeam' | 'deleteTeam'; team: Team }
  | null

function TeamsTab({ product }: { product: Product }) {
  const [dialog, setDialog] = useState<TeamDialogState>(null)
  const [openTeamId, setOpenTeamId] = useState<number | null>(null)
  const [page, setPage] = useState(0)
  const { canManageProjects, canManageMembers } = usePermissions()
  const teams = useTeams(product.id, page)
  const orgMembers = useOrgMembers()
  const openTeam = teams.data?.items.find((team) => team.id === openTeamId)
  const close = () => setDialog(null)

  // Deleting the last team of the last page leaves the page empty.
  const totalPages = teams.data?.metadata.totalPages
  if (!teams.isPlaceholderData && totalPages !== undefined && page > 0 && page >= totalPages) {
    setPage(Math.max(0, totalPages - 1))
  }

  function leadName(team: Team) {
    if (team.leadUserId === null) return null
    if (orgMembers.data) return memberName(team.leadUserId, orgMembers.data)
    return orgMembers.isError ? 'unavailable' : null
  }

  const newTeamButton = canManageProjects && (
    <Button size="lg" onClick={() => setDialog({ kind: 'createTeam' })}>
      <Plus aria-hidden />
      New team
    </Button>
  )
  const hasNoTeams = teams.data?.metadata.totalItems === 0

  let teamList
  if (teams.isError) {
    teamList = <LoadError title="Teams could not be loaded" error={teams.error} onRetry={() => void teams.refetch()} />
  } else if (!teams.data) {
    teamList = (
      <div role="status" className="space-y-3">
        <span className="sr-only">Loading teams…</span>
        <Skeleton className="h-28 w-full" />
        <Skeleton className="h-28 w-full" />
      </div>
    )
  } else if (hasNoTeams) {
    teamList = (
      <EmptyState
        icon={Users}
        title="No teams yet"
        description={
          canManageProjects
            ? 'Create the first team that works on this product.'
            : 'Teams appear here once an administrator creates them.'
        }
      >
        {newTeamButton}
      </EmptyState>
    )
  } else {
    teamList = (
      <>
        <ul className="space-y-3">
          {teams.data.items.map((team) => (
            <TeamCard
              key={team.id}
              team={team}
              leadName={leadName(team)}
              selected={team.id === openTeamId}
              canManageMembers={canManageMembers(team)}
              onOpen={() => setOpenTeamId(team.id)}
              onEdit={canManageProjects ? () => setDialog({ kind: 'editTeam', team }) : undefined}
              onDelete={canManageProjects ? () => setDialog({ kind: 'deleteTeam', team }) : undefined}
            />
          ))}
        </ul>
        <Pagination metadata={teams.data.metadata} onPageChange={setPage} />
      </>
    )
  }

  return (
    <section aria-labelledby="teams-heading" className="space-y-3">
      <div className="flex items-center justify-between gap-3">
        <h2 id="teams-heading" className="text-headline-sm">Teams</h2>
        {!hasNoTeams && newTeamButton}
      </div>
      {teamList}

      {openTeam && (
        <TeamMembersPanel
          team={openTeam}
          canManage={canManageMembers(openTeam)}
          onClose={() => setOpenTeamId(null)}
        />
      )}

      {dialog?.kind === 'createTeam' && <TeamDialog productId={product.id} onClose={close} />}
      {dialog?.kind === 'editTeam' && <TeamDialog productId={product.id} team={dialog.team} onClose={close} />}
      {dialog?.kind === 'deleteTeam' && (
        <DeleteTeamDialog productId={product.id} team={dialog.team} onClose={close} />
      )}
    </section>
  )
}

function DeleteTeamDialog({ productId, team, onClose }: { productId: number; team: Team; onClose: () => void }) {
  const remove = useDeleteTeam(productId)

  return (
    <ConfirmDialog
      open
      onOpenChange={(open) => !open && onClose()}
      title="Delete team?"
      description={`"${team.name}" and its member list will be deleted.`}
      confirmLabel="Delete team"
      destructive
      pending={remove.isPending}
      onConfirm={() => remove.mutate(team.id, { onSettled: onClose })}
    />
  )
}
