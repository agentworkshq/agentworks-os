import { LoaderCircle, Sparkles } from 'lucide-react'
import { useState } from 'react'
import { toast } from 'sonner'
import { FormField } from '@/components/FormField'
import { SelectField } from '@/components/SelectField'
import { Button } from '@/components/ui/button'
import { Dialog, DialogContent, DialogDescription, DialogHeader, DialogTitle } from '@/components/ui/dialog'
import { Input } from '@/components/ui/input'
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select'
import { Textarea } from '@/components/ui/textarea'
import { toastError } from '@/lib/notify'
import {
  AI_PRIVACY_NOTE,
  aiErrorMessage,
  DEFAULT_SUGGESTION_COUNT,
  FOCUS_MAX_LENGTH,
  SUGGESTION_COUNTS,
  SUGGESTION_DESCRIPTION_MAX_LENGTH,
  SUGGESTION_TITLE_MAX_LENGTH,
} from '../aiApi'
import { useAddSuggestedTasks, useSuggestTasks } from '../aiQueries'
import type { Goal } from '../goalsApi'
import { priorityLabels } from '../taskLabels'
import { TASK_PRIORITIES, type TaskPriority } from '../tasksApi'

type SuggestTasksDialogProps = {
  goal: Goal
  onClose: () => void
}

/** A suggestion the person may change before it becomes a task. */
type Item = {
  key: number
  checked: boolean
  title: string
  description: string
  priority: TaskPriority
}

/**
 * Asks the AI for task ideas for a goal and lets the person choose, change and add them. Nothing becomes a task
 * until the person presses the add button. The suggestions live in this dialog only: they are not saved anywhere.
 */
export function SuggestTasksDialog({ goal, onClose }: SuggestTasksDialogProps) {
  const [focus, setFocus] = useState('')
  const [count, setCount] = useState(String(DEFAULT_SUGGESTION_COUNT))
  const [items, setItems] = useState<Item[] | null>(null)
  const [notes, setNotes] = useState({ inputTruncated: false, droppedDuplicates: false })
  const [added, setAdded] = useState(0)
  // What the last attempt to add the tasks did, when it stopped early.
  const [report, setReport] = useState<string | null>(null)
  const suggest = useSuggestTasks(goal.id)
  const add = useAddSuggestedTasks(goal.productId, goal.id)
  const busy = suggest.isPending || add.isPending

  const chosen = (items ?? []).filter((item) => item.checked)
  const missingTitle = chosen.some((item) => item.title.trim() === '')

  function generate() {
    setReport(null)
    suggest.mutate(
      { focus: focus.trim() || null, count: Number(count) },
      {
        onSuccess: (result) => {
          // A new request replaces the list, as it was before.
          setItems(
            result.suggestions.map((suggestion, index) => ({
              key: index,
              checked: true,
              title: suggestion.title,
              description: suggestion.description,
              priority: suggestion.priority,
            })),
          )
          setNotes({ inputTruncated: result.inputTruncated, droppedDuplicates: result.droppedDuplicates })
        },
      },
    )
  }

  function change(key: number, patch: Partial<Item>) {
    setItems((current) => current && current.map((item) => (item.key === key ? { ...item, ...patch } : item)))
  }

  function addSelected() {
    const tasks = chosen.map((item) => ({
      title: item.title.trim(),
      description: item.description.trim() || null,
      priority: item.priority,
    }))
    setReport(null)
    setAdded(0)
    add.mutate(
      { tasks, onProgress: setAdded },
      {
        onSuccess: ({ created, failure }) => {
          if (created > 0) toast.success(created === 1 ? '1 task added' : `${created} tasks added`)
          if (!failure) {
            onClose()
            return
          }
          // What was created is done. The refused task and the ones after it stay in the list.
          const createdKeys = new Set(chosen.slice(0, created).map((item) => item.key))
          setItems((current) => current && current.filter((item) => !createdKeys.has(item.key)))
          const left = chosen.slice(created)
          const rest = left.length - 1
          setReport(
            `${created} of ${chosen.length} ${chosen.length === 1 ? 'task was' : 'tasks were'} added. ` +
              `Not added: “${left[0].title.trim()}”${rest > 0 ? ` and ${rest} more` : ''}. ${failure.error.message}`,
          )
        },
        onError: (error) => toastError(error),
      },
    )
  }

  let status = ''
  if (suggest.isPending) status = 'Generating suggestions…'
  else if (add.isPending) status = `Adding ${added} of ${chosen.length}…`
  else if (suggest.error) status = aiErrorMessage(suggest.error)
  else if (items) status = `${items.length} ${items.length === 1 ? 'suggestion' : 'suggestions'} ready. ${chosen.length} selected.`

  return (
    <Dialog open onOpenChange={(open) => !open && !busy && onClose()}>
      <DialogContent className="max-h-[calc(100svh-2rem)] overflow-y-auto sm:max-w-2xl">
        <DialogHeader className="pr-8">
          <DialogTitle>Suggest tasks</DialogTitle>
          <DialogDescription>
            Ask for task ideas that help reach “{goal.title}”. Only the goal, its product name and the titles of its
            tasks are sent.
          </DialogDescription>
        </DialogHeader>

        <div className="space-y-4">
          <p className="flex items-start gap-2 rounded-lg bg-info-surface px-3 py-2 text-body-sm text-info-surface-foreground">
            <Sparkles aria-hidden className="mt-0.5 size-4 shrink-0" />
            AI suggestions can be wrong. Review before adding.
          </p>
          <p className="text-body-sm text-muted-foreground">{AI_PRIVACY_NOTE}</p>

          <div className="grid gap-3 sm:grid-cols-[1fr_8rem]">
            <FormField
              label="Focus (optional)"
              hint={`${focus.length}/${FOCUS_MAX_LENGTH}`}
              value={focus}
              maxLength={FOCUS_MAX_LENGTH}
              placeholder="For example: onboarding"
              disabled={busy}
              onValueChange={setFocus}
            />
            <SelectField label="Tasks" value={count} onValueChange={setCount}>
              {SUGGESTION_COUNTS.map((option) => (
                <SelectItem key={option} value={String(option)}>
                  {option}
                </SelectItem>
              ))}
            </SelectField>
          </div>

          <div className="flex justify-end">
            <Button type="button" variant={items ? 'outline' : 'default'} disabled={busy} onClick={generate}>
              {suggest.isPending ? (
                <LoaderCircle aria-hidden className="motion-safe:animate-spin" />
              ) : (
                <Sparkles aria-hidden />
              )}
              {items ? 'Regenerate' : 'Generate'}
            </Button>
          </div>

          {/* Announced politely: loading, the result and the progress of adding. */}
          <p aria-live="polite" className={status && items && !suggest.error ? 'text-body-sm text-muted-foreground' : 'sr-only'}>
            {status}
          </p>

          {suggest.error && (
            <p className="rounded-lg bg-destructive-surface px-3 py-2 text-body-sm text-destructive-surface-foreground">
              {aiErrorMessage(suggest.error)}
            </p>
          )}

          {items && (notes.inputTruncated || notes.droppedDuplicates) && (
            <p className="rounded-lg bg-highlight px-3 py-2 text-body-sm text-muted-foreground">
              {notes.inputTruncated && 'Part of a long goal or task list was left out of the request, so the ideas may miss some context. '}
              {notes.droppedDuplicates && 'Ideas that repeat an existing task or another idea were left out.'}
            </p>
          )}

          {items && items.length === 0 && (
            <p className="rounded-lg bg-highlight px-3 py-6 text-center text-body-md text-muted-foreground">
              No suggestions are left. Generate again for new ideas.
            </p>
          )}

          {items && items.length > 0 && (
            <ul className="space-y-3">
              {items.map((item, index) => (
                <li key={item.key} className="space-y-2 rounded-lg border p-3">
                  <div className="flex items-start gap-3">
                    <input
                      type="checkbox"
                      aria-label={`Add suggestion ${index + 1}`}
                      className="mt-2 size-4 shrink-0 rounded-sm accent-primary focus-ring"
                      checked={item.checked}
                      disabled={add.isPending}
                      onChange={(event) => change(item.key, { checked: event.target.checked })}
                    />
                    <div className="min-w-0 flex-1 space-y-2">
                      <Input
                        aria-label={`Title of suggestion ${index + 1}`}
                        value={item.title}
                        maxLength={SUGGESTION_TITLE_MAX_LENGTH}
                        disabled={add.isPending}
                        aria-invalid={item.checked && item.title.trim() === '' ? true : undefined}
                        onChange={(event) => change(item.key, { title: event.target.value })}
                      />
                      <Textarea
                        aria-label={`Description of suggestion ${index + 1}`}
                        value={item.description}
                        maxLength={SUGGESTION_DESCRIPTION_MAX_LENGTH}
                        placeholder="No description"
                        disabled={add.isPending}
                        onChange={(event) => change(item.key, { description: event.target.value })}
                      />
                      <Select
                        value={item.priority}
                        disabled={add.isPending}
                        onValueChange={(value) => change(item.key, { priority: value as TaskPriority })}
                      >
                        <SelectTrigger aria-label={`Priority of suggestion ${index + 1}`} className="w-full sm:w-44">
                          <SelectValue />
                        </SelectTrigger>
                        <SelectContent position="popper">
                          {TASK_PRIORITIES.map((priority) => (
                            <SelectItem key={priority} value={priority}>
                              {`Priority: ${priorityLabels[priority]}`}
                            </SelectItem>
                          ))}
                        </SelectContent>
                      </Select>
                    </div>
                  </div>
                </li>
              ))}
            </ul>
          )}

          {report && (
            <p role="alert" className="rounded-lg bg-destructive-surface px-3 py-2 text-body-sm text-destructive-surface-foreground">
              {report}
            </p>
          )}
          {missingTitle && (
            <p className="text-body-sm text-muted-foreground">Give every selected suggestion a title.</p>
          )}

          <div className="flex flex-col-reverse gap-2 sm:flex-row sm:justify-end">
            <Button type="button" variant="outline" disabled={busy} onClick={onClose}>
              Cancel
            </Button>
            <Button type="button" disabled={busy || chosen.length === 0 || missingTitle} onClick={addSelected}>
              {add.isPending && <LoaderCircle aria-hidden className="motion-safe:animate-spin" />}
              {add.isPending ? `Adding ${added} of ${chosen.length}…` : 'Add selected tasks'}
            </Button>
          </div>
        </div>
      </DialogContent>
    </Dialog>
  )
}
