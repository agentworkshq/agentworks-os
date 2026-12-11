import { LoaderCircle, Sparkles } from 'lucide-react'
import { type FormEvent, lazy, Suspense, useEffect, useId, useState } from 'react'
import { LoadError } from '@/components/LoadError'
import { Button } from '@/components/ui/button'
import { Sheet, SheetContent, SheetDescription, SheetHeader, SheetTitle } from '@/components/ui/sheet'
import { Skeleton } from '@/components/ui/skeleton'
import { aiErrorMessage } from '../aiApi'
import { useAiEnabled, useSummarizeTask } from '../aiQueries'
import { useTaskPermissions } from '../permissions'
import { formFromTask, inputFromForm, type TaskForm } from '../taskForm'
import { useComments, useSaveTask, useTask } from '../taskQueries'
import type { Task } from '../tasksApi'
import { DeleteTaskDialog } from './DeleteTaskDialog'
import { TaskComments } from './TaskComments'
import { TaskFields } from './TaskFields'

// Loaded when the first summary is asked for, so that it stays out of the main bundle.
const TaskSummaryCard = lazy(async () => ({ default: (await import('./TaskSummaryCard')).TaskSummaryCard }))

type Summarize = ReturnType<typeof useSummarizeTask>

type TaskPanelProps = {
  taskId: number
  onClose: () => void
}

/** The side panel of one task. It is open for as long as it is rendered. */
export function TaskPanel({ taskId, onClose }: TaskPanelProps) {
  const task = useTask(taskId)
  const aiEnabled = useAiEnabled()
  const summarize = useSummarizeTask(taskId)
  const comments = useComments(taskId)
  const { reset } = summarize

  // A summary belongs to the task it was written for, and to this visit of the panel.
  useEffect(() => reset(), [taskId, reset])

  // Known only once the comments are loaded; before that the server decides.
  const nothingToSummarize =
    task.data !== undefined &&
    !task.data.description?.trim() &&
    comments.data !== undefined &&
    (comments.data.pages[0]?.metadata.totalItems ?? 0) === 0

  return (
    <Sheet open onOpenChange={(open) => !open && onClose()}>
      <SheetContent className="w-full gap-0 sm:max-w-lg">
        <SheetHeader className="border-b px-5 py-4 pr-14">
          <SheetTitle className="text-headline-md wrap-anywhere">{task.data?.title ?? 'Task'}</SheetTitle>
          <SheetDescription className="text-body-md">
            {task.data ? `In ${task.data.productName}` : 'Details of the task.'}
          </SheetDescription>
          {task.data && aiEnabled && (
            <div className="space-y-1 pt-1">
              <Button
                type="button"
                variant="secondary"
                size="sm"
                // Not disabled, so that it stays reachable by keyboard and its reason can be read.
                aria-disabled={nothingToSummarize || summarize.isPending ? true : undefined}
                aria-describedby={nothingToSummarize ? 'summarize-reason' : undefined}
                className="aria-disabled:cursor-not-allowed aria-disabled:opacity-50"
                onClick={() => !nothingToSummarize && !summarize.isPending && summarize.mutate()}
              >
                {summarize.isPending ? (
                  <LoaderCircle aria-hidden className="motion-safe:animate-spin" />
                ) : (
                  <Sparkles aria-hidden />
                )}
                Summarize
              </Button>
              {nothingToSummarize && (
                <p id="summarize-reason" className="text-body-sm text-muted-foreground">
                  Add a description or a comment to summarize this task.
                </p>
              )}
            </div>
          )}
        </SheetHeader>
        {task.data ? (
          // Keyed, so that the form starts afresh when another task is shown.
          <TaskPanelForm key={task.data.id} task={task.data} onClose={onClose} summarize={aiEnabled ? summarize : undefined} />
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

function TaskPanelForm({ task, onClose, summarize }: { task: Task; onClose: () => void; summarize?: Summarize }) {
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
          {summarize && (
            // Always present while summaries are offered, so that a change of its text is announced.
            <p aria-live="polite" className="sr-only">
              {summarize.isPending
                ? 'Summarizing the task…'
                : summarize.error
                  ? aiErrorMessage(summarize.error)
                  : summarize.data
                    ? 'The summary is ready.'
                    : ''}
            </p>
          )}
          {summarize && (summarize.isPending || summarize.data || summarize.error) && (
            <Suspense fallback={null}>
              <TaskSummaryCard
                result={summarize.data}
                pending={summarize.isPending}
                error={summarize.error}
                onRegenerate={() => summarize.mutate()}
              />
            </Suspense>
          )}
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
