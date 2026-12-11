import {
  type Announcements,
  closestCorners,
  DndContext,
  type DragEndEvent,
  DragOverlay,
  type DragOverEvent,
  type DragStartEvent,
  KeyboardSensor,
  MouseSensor,
  TouchSensor,
  useDroppable,
  useSensor,
  useSensors,
  type UniqueIdentifier,
} from '@dnd-kit/core'
import { arrayMove, SortableContext, sortableKeyboardCoordinates, useSortable, verticalListSortingStrategy } from '@dnd-kit/sortable'
import { CSS } from '@dnd-kit/utilities'
import { Inbox, Info, Plus } from 'lucide-react'
import { type ReactNode, useState } from 'react'
import { LoadError } from '@/components/LoadError'
import { Button } from '@/components/ui/button'
import { Skeleton } from '@/components/ui/skeleton'
import { cn } from '@/lib/utils'
import { useGoalOptions } from '../goalQueries'
import { useTaskPermissions } from '../permissions'
import { useBoardGoalParam } from '../taskParams'
import { statusLabels } from '../taskLabels'
import { useBoard, useMoveTask } from '../taskQueries'
import { type Board, TASK_STATUSES, type Task, type TaskStatus } from '../tasksApi'
import { TaskCard } from './TaskCard'
import { GoalFilter } from './TaskFilterBar'

type Columns = Board['columns']

type TaskBoardProps = {
  productId: number
  onOpenTask: (taskId: number) => void
  onAddTask: (status: TaskStatus) => void
  /** The control that sits at the end of the filter row. */
  action?: ReactNode
}

const isStatus = (id: UniqueIdentifier): id is TaskStatus => typeof id === 'string'

/** The column that holds the task, or the column itself when the id is a column's. */
function columnOf(id: UniqueIdentifier, columns: Columns): TaskStatus | undefined {
  if (isStatus(id)) return TASK_STATUSES.find((status) => status === id)
  return TASK_STATUSES.find((status) => columns[status].some((task) => task.id === id))
}

const findTask = (id: UniqueIdentifier, columns: Columns) =>
  TASK_STATUSES.flatMap((status) => columns[status]).find((task) => task.id === id)

export function TaskBoard({ productId, onOpenTask, onAddTask, action }: TaskBoardProps) {
  const { goalId, setGoalId } = useBoardGoalParam()
  const goals = useGoalOptions(productId)
  const board = useBoard(productId, goalId)
  const move = useMoveTask(productId, goalId)
  const { canEdit } = useTaskPermissions()
  // The columns while a card is being dragged. Otherwise the board is what the server last said.
  const [dragging, setDragging] = useState<Columns | null>(null)
  const [activeId, setActiveId] = useState<UniqueIdentifier | null>(null)

  const sensors = useSensors(
    useSensor(MouseSensor, { activationConstraint: { distance: 6 } }),
    // A short press starts a drag, so that a swipe still scrolls the page.
    useSensor(TouchSensor, { activationConstraint: { delay: 200, tolerance: 8 } }),
    useSensor(KeyboardSensor, {
      coordinateGetter: sortableKeyboardCoordinates,
      // Enter is left for opening the task.
      keyboardCodes: { start: ['Space'], cancel: ['Escape'], end: ['Space'] },
    }),
  )

  // The board endpoint takes the goal and nothing else, so that is the only filter offered.
  const filterBar = (
    <div className="flex flex-wrap items-center gap-3">
      <GoalFilter goals={goals.data ?? []} goalId={goalId} onChange={setGoalId} />
      {action && <div className="ml-auto">{action}</div>}
    </div>
  )

  if (board.isError && !board.data) {
    return (
      <div className="space-y-4">
        {filterBar}
        <LoadError title="The board could not be loaded" error={board.error} onRetry={() => void board.refetch()} />
      </div>
    )
  }
  if (!board.data) {
    return (
      <div className="space-y-4">
        {filterBar}
        <div role="status" className="grid gap-4 md:grid-cols-2 xl:grid-cols-4">
          <span className="sr-only">Loading board…</span>
          {TASK_STATUSES.map((status) => (
            <Skeleton key={status} className="h-60 w-full" />
          ))}
        </div>
      </div>
    )
  }

  const data = board.data
  const columns = dragging ?? data.columns
  const activeTask = activeId === null ? undefined : findTask(activeId, columns)

  function handleDragStart({ active }: DragStartEvent) {
    setActiveId(active.id)
    setDragging(data.columns)
  }

  function handleDragOver({ active, over }: DragOverEvent) {
    if (!over) return
    setDragging((current) => {
      if (!current) return current
      const from = columnOf(active.id, current)
      const to = columnOf(over.id, current)
      if (!from || !to || from === to) return current
      const task = current[from].find((candidate) => candidate.id === active.id)
      if (!task) return current

      const target = current[to]
      const overIndex = target.findIndex((candidate) => candidate.id === over.id)
      const translated = active.rect.current.translated
      const below = overIndex >= 0 && translated !== null && translated.top > over.rect.top + over.rect.height / 2
      const index = overIndex >= 0 ? overIndex + (below ? 1 : 0) : target.length
      return {
        ...current,
        [from]: current[from].filter((candidate) => candidate.id !== active.id),
        [to]: [...target.slice(0, index), { ...task, status: to }, ...target.slice(index)],
      }
    })
  }

  function handleDragEnd({ active, over }: DragEndEvent) {
    const current = dragging
    setActiveId(null)
    setDragging(null)
    if (!current || !over) return

    const status = columnOf(active.id, current)
    const overStatus = columnOf(over.id, current)
    if (!status || !overStatus) return

    let next = current
    if (status === overStatus) {
      const items = current[status]
      const from = items.findIndex((task) => task.id === active.id)
      // Dropped on the column itself: the end of it.
      const to = isStatus(over.id) ? items.length - 1 : items.findIndex((task) => task.id === over.id)
      if (from >= 0 && to >= 0 && from !== to) next = { ...current, [status]: arrayMove(items, from, to) }
    }

    const position = next[status].findIndex((task) => task.id === active.id)
    const original = TASK_STATUSES.flatMap((column) => data.columns[column]).find((task) => task.id === active.id)
    if (!original || position < 0) return
    if (original.status === status && data.columns[status].findIndex((task) => task.id === active.id) === position) return

    move({
      task: original,
      status,
      position,
      previous: data,
      next: {
        ...data,
        columns: Object.fromEntries(
          TASK_STATUSES.map((column) => [
            column,
            next[column].map((task, index) => ({ ...task, status: column, position: index })),
          ]),
        ) as Columns,
      },
    })
  }

  function reset() {
    setActiveId(null)
    setDragging(null)
  }

  const describe = (id: UniqueIdentifier) => {
    const task = findTask(id, columns)
    return task ? `task "${task.title}"` : 'the task'
  }
  const place = (id: UniqueIdentifier | undefined) => {
    const status = id === undefined ? undefined : columnOf(id, columns)
    if (!status) return 'nowhere'
    const index = columns[status].findIndex((task) => task.id === id)
    return index >= 0
      ? `position ${index + 1} of ${columns[status].length} in ${statusLabels[status]}`
      : `the end of ${statusLabels[status]}`
  }
  const announcements: Announcements = {
    onDragStart: ({ active }) => `Picked up ${describe(active.id)}.`,
    onDragOver: ({ active, over }) => (over ? `${describe(active.id)} is over ${place(over.id)}.` : undefined),
    onDragEnd: ({ active, over }) =>
      over ? `Dropped ${describe(active.id)} at ${place(active.id)}.` : `Dropped ${describe(active.id)} outside a column.`,
    onDragCancel: ({ active }) => `Moving ${describe(active.id)} was cancelled.`,
  }

  return (
    <div className="space-y-4">
      {filterBar}
      {data.truncated && (
        <p role="status" className="flex items-start gap-2.5 rounded-lg bg-primary-soft px-3 py-2.5 text-body-md text-primary-soft-foreground">
          <Info aria-hidden className="mt-0.5 size-4 shrink-0" />
          <span>
            This product has more than {data.limit} tasks, so the board shows only the first {data.limit}. Use the
            list to see all of them.
          </span>
        </p>
      )}
      <DndContext
        sensors={sensors}
        collisionDetection={closestCorners}
        accessibility={{ announcements }}
        onDragStart={handleDragStart}
        onDragOver={handleDragOver}
        onDragEnd={handleDragEnd}
        onDragCancel={reset}
      >
        <div className="grid items-start gap-4 md:grid-cols-2 xl:grid-cols-4">
          {TASK_STATUSES.map((status) => (
            <BoardColumn
              key={status}
              status={status}
              tasks={columns[status]}
              canDrag={canEdit}
              onOpenTask={onOpenTask}
              onAddTask={() => onAddTask(status)}
            />
          ))}
        </div>
        <DragOverlay>{activeTask && <TaskCard task={activeTask} className="rotate-2 shadow-modal" />}</DragOverlay>
      </DndContext>
    </div>
  )
}

type BoardColumnProps = {
  status: TaskStatus
  tasks: Task[]
  canDrag: (task: Task) => boolean
  onOpenTask: (taskId: number) => void
  onAddTask: () => void
}

function BoardColumn({ status, tasks, canDrag, onOpenTask, onAddTask }: BoardColumnProps) {
  const { setNodeRef, isOver } = useDroppable({ id: status })
  const headingId = `column-${status}`

  return (
    <section
      ref={setNodeRef}
      aria-labelledby={headingId}
      className={cn('flex flex-col gap-2 rounded-card border bg-highlight p-3', isOver && 'border-ring')}
    >
      <h3 id={headingId} className="flex items-center gap-2 px-1 text-headline-sm">
        {statusLabels[status]}
        <span className="rounded-full border bg-card px-2 text-label-sm text-muted-foreground">
          {tasks.length}
          <span className="sr-only"> tasks</span>
        </span>
      </h3>
      <SortableContext items={tasks.map((task) => task.id)} strategy={verticalListSortingStrategy}>
        <ul className="flex min-h-16 flex-col gap-2">
          {tasks.map((task) => (
            <SortableTask key={task.id} task={task} draggable={canDrag(task)} onOpen={() => onOpenTask(task.id)} />
          ))}
          {tasks.length === 0 && (
            <li className="flex flex-col items-center gap-1 rounded-lg border border-dashed border-subtle-foreground/60 py-6 text-body-sm text-muted-foreground">
              <Inbox aria-hidden className="size-5" />
              No tasks
            </li>
          )}
        </ul>
      </SortableContext>
      <Button variant="ghost" size="sm" className="justify-start text-muted-foreground" onClick={onAddTask}>
        <Plus aria-hidden />
        Add task
        <span className="sr-only"> to {statusLabels[status]}</span>
      </Button>
    </section>
  )
}

type SortableTaskProps = {
  task: Task
  draggable: boolean
  onOpen: () => void
}

function SortableTask({ task, draggable, onOpen }: SortableTaskProps) {
  const { attributes, listeners, setNodeRef, transform, transition, isDragging } = useSortable({
    id: task.id,
    disabled: !draggable,
  })

  return (
    <li ref={setNodeRef} style={{ transform: CSS.Transform.toString(transform), transition }}>
      <div
        {...attributes}
        {...listeners}
        role="button"
        tabIndex={0}
        aria-label={task.title}
        aria-roledescription={draggable ? 'draggable task' : 'task'}
        // A task that cannot be dragged can still be opened.
        aria-disabled={undefined}
        onClick={onOpen}
        onKeyDown={(event) => {
          listeners?.onKeyDown?.(event)
          if (event.key === 'Enter' && event.target === event.currentTarget) onOpen()
        }}
        className={cn(
          'block rounded-lg text-left outline-none focus-ring',
          draggable ? 'cursor-grab active:cursor-grabbing' : 'cursor-pointer',
          isDragging && 'opacity-40',
        )}
      >
        <TaskCard task={task} />
      </div>
    </li>
  )
}
