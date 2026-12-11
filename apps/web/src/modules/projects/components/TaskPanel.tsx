import { LoaderCircle } from 'lucide-react'
import { type FormEvent, useId, useState } from 'react'
import { LoadError } from '@/components/LoadError'
import { Button } from '@/components/ui/button'
import { Sheet, SheetContent, SheetDescription, SheetHeader, SheetTitle } from '@/components/ui/sheet'
import { Skeleton } from '@/components/ui/skeleton'
import { useTaskPermissions } from '../permissions'
import { formFromTask, inputFromForm, type TaskForm } from '../taskForm'
import { useSaveTask, useTask } from '../taskQueries'
import type { Task } from '../tasksApi'
import { DeleteTaskDialog } from './DeleteTaskDialog'
import { TaskComments } from './TaskComments'
import { TaskFields } from './TaskFields'

type TaskPanelProps = {
  taskId: number
  onClose: () => void
}

/** The side panel of one task. It is open for as long as it is rendered. */
export function TaskPanel({ taskId, onClose }: TaskPanelProps) {
  const task = useTask(taskId)

  return (
    <Sheet open onOpenChange={(open) => !open && onClose()}>
      <SheetContent className="w-full gap-0 sm:max-w-lg">
        <SheetHeader className="border-b px-5 py-4 pr-14">
          <SheetTitle className="text-headline-md wrap-anywhere">{task.data?.title ?? 'Task'}</SheetTitle>
          <SheetDescription className="text-body-md">
            {task.data ? `In ${task.data.productName}` : 'Details of the task.'}
          </SheetDescription>
        </SheetHeader>
        {task.data ? (
          // Keyed, so that the form starts afresh when another task is shown.
          <TaskPanelForm key={task.data.id} task={task.data} onClose={onClose} />
        ) : task.isError ? (
          <div className="p-5">
            <LoadError
              title="The task could not be loaded"
              error={task.error}
              onRetry={() => void task.refetch()}
            />
          </div>
        ) : (
          <div role="status" className="space-y-4 p-5">
            <span className="sr-only">Loading task…</span>
            <Skeleton className="h-10 w-full" />
            <Skeleton className="h-10 w-full" />
            <Skeleton className="h-10 w-full" />
            <Skeleton className="h-24 w-full" />
          </div>
        )}
      </SheetContent>
    </Sheet>
  )
}

function TaskPanelForm({ task, onClose }: { task: Task; onClose: () => void }) {
  const [form, setForm] = useState<TaskForm>(() => formFromTask(task))
  const [deleting, setDeleting] = useState(false)
  const formId = useId()
  const { canEdit, canDelete } = useTaskPermissions()
  const save = useSaveTask(task.id)
  const editable = canEdit(task)

  function submit(event: FormEvent) {
    event.preventDefault()
    const { status, ...input } = inputFromForm(form)
    save.mutate(
      { input, moveTo: status === task.status ? undefined : status },
      { onSuccess: onClose },
    )
  }

  return (
    <>
      <div className="flex min-h-0 flex-1 flex-col">
        <div className="flex-1 space-y-5 overflow-y-auto p-5">
          <form id={formId} noValidate onSubmit={submit} className="space-y-4">
            {!editable && (
              <p className="rounded-lg bg-highlight px-3 py-2 text-body-sm text-muted-foreground">
                Only the assignee, the reporter, leads and administrators can change this task.
              </p>
            )}
            <TaskFields
              productId={task.productId}
              task={task}
              form={form}
              onChange={(patch) => setForm((current) => ({ ...current, ...patch }))}
              error={save.error}
              disabled={!editable}
            />
          </form>
          <TaskComments taskId={task.id} />
        </div>
        <div className="flex items-center gap-2 border-t px-5 py-3">
          {canDelete && (
            <Button type="button" variant="ghost" className="text-destructive hover:bg-destructive-surface" onClick={() => setDeleting(true)}>
              Delete task
            </Button>
          )}
          <div className="ml-auto flex gap-2">
            <Button type="button" variant="outline" onClick={onClose}>
              {editable ? 'Cancel' : 'Close'}
            </Button>
            {editable && (
              <Button type="submit" form={formId} disabled={save.isPending}>
                {save.isPending && <LoaderCircle aria-hidden className="animate-spin" />}
                Save
              </Button>
            )}
          </div>
        </div>
      </div>
      {deleting && <DeleteTaskDialog task={task} onDeleted={onClose} onClose={() => setDeleting(false)} />}
    </>
  )
}
