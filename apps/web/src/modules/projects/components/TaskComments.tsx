import { LoaderCircle, MessageSquare } from 'lucide-react'
import { type KeyboardEvent, useId, useState } from 'react'
import { ConfirmDialog } from '@/components/ConfirmDialog'
import { InitialsAvatar } from '@/components/InitialsAvatar'
import { LoadError } from '@/components/LoadError'
import { StatusBadge } from '@/components/StatusBadge'
import { Button } from '@/components/ui/button'
import { Skeleton } from '@/components/ui/skeleton'
import { cn } from '@/lib/utils'
import { Textarea } from '@/components/ui/textarea'
import { toFormErrors } from '@/lib/formErrors'
import { formatDateTime, formatRelative } from '@/lib/format'
import { useCurrentUser } from '@/modules/core/auth'
import { FORMER_MEMBER } from '../members'
import { useAddComment, useComments, useDeleteComment, useEditComment } from '../taskQueries'
import { COMMENT_MAX_LENGTH, type TaskComment } from '../tasksApi'

/** The counter appears when the text comes this close to the limit. */
const COUNTER_FROM = COMMENT_MAX_LENGTH - 400

const labels = { body: 'Comment' }

/** Ctrl+Enter, or Cmd+Enter on a Mac, sends what is typed. */
const isSubmitKey = (event: KeyboardEvent) => event.key === 'Enter' && (event.ctrlKey || event.metaKey)

export function TaskComments({ taskId }: { taskId: number }) {
  const comments = useComments(taskId)
  const add = useAddComment(taskId)
  const [deleting, setDeleting] = useState<TaskComment | null>(null)
  const remove = useDeleteComment(taskId)
  const items = comments.data?.pages.flatMap((page) => page.items) ?? []
  const total = comments.data?.pages[0]?.metadata.totalItems ?? 0

  /** A new comment is the last one, so every page before it has to be there to show it. */
  async function showAll() {
    await comments.refetch()
    // Does nothing once the last page is there.
    let result = await comments.fetchNextPage()
    while (result.hasNextPage) result = await comments.fetchNextPage()
  }

  let list
  if (comments.isError && !comments.data) {
    list = <LoadError title="Comments could not be loaded" error={comments.error} onRetry={() => void comments.refetch()} />
  } else if (!comments.data) {
    list = (
      <div role="status" className="space-y-4">
        <span className="sr-only">Loading comments…</span>
        {[0, 1].map((placeholder) => (
          <div key={placeholder} className="flex gap-3">
            <Skeleton className="size-8 shrink-0 rounded-full" />
            <div className="flex-1 space-y-2">
              <Skeleton className="h-4 w-40" />
              <Skeleton className="h-10 w-full" />
            </div>
          </div>
        ))}
      </div>
    )
  } else if (items.length === 0) {
    list = (
      <p className="flex flex-col items-center gap-1 rounded-lg border-2 border-dashed py-6 text-body-md text-muted-foreground">
        <MessageSquare aria-hidden className="size-5" />
        No comments yet
      </p>
    )
  } else {
    list = (
      <>
        <ul className="space-y-5">
          {items.map((comment) => (
            <CommentItem key={comment.id} comment={comment} taskId={taskId} onDelete={() => setDeleting(comment)} />
          ))}
        </ul>
        {comments.hasNextPage && (
          <Button
            variant="outline"
            className="w-full"
            disabled={comments.isFetchingNextPage}
            onClick={() => void comments.fetchNextPage()}
          >
            {comments.isFetchingNextPage && <LoaderCircle aria-hidden className="animate-spin" />}
            Load more
          </Button>
        )}
      </>
    )
  }

  return (
    <section aria-labelledby="comments-heading" className="space-y-4 border-t pt-5">
      <h3 id="comments-heading" className="text-headline-sm">
        Comments{comments.data && total > 0 && <span className="ml-2 text-body-md font-normal text-muted-foreground">{total}</span>}
      </h3>
      {list}
      <CommentInput
        label="Write a comment"
        placeholder="Write a comment…"
        submitLabel="Comment"
        pending={add.isPending}
        error={add.error}
        onSubmit={(body, onDone) => add.mutate(body, { onSuccess: () => { onDone(); void showAll() } })}
      />
      {deleting && (
        <ConfirmDialog
          open
          onOpenChange={(open) => !open && setDeleting(null)}
          title="Delete comment?"
          description="The comment will be deleted for everyone."
          confirmLabel="Delete comment"
          destructive
          pending={remove.isPending}
          onConfirm={() => remove.mutate(deleting.id, { onSettled: () => setDeleting(null) })}
        />
      )}
    </section>
  )
}

type CommentItemProps = {
  comment: TaskComment
  taskId: number
  onDelete: () => void
}

function CommentItem({ comment, taskId, onDelete }: CommentItemProps) {
  const { data } = useCurrentUser()
  const [editing, setEditing] = useState(false)
  const edit = useEditComment(taskId)
  const isAuthor = data?.user.id === comment.author.id
  const canDelete = isAuthor || data?.role === 'ADMIN'
  const { author } = comment

  return (
    <li className="flex gap-3">
      <InitialsAvatar name={author.name} className="size-8 text-caption" />
      <div className="min-w-0 flex-1">
        <div className="flex flex-wrap items-center gap-x-2 gap-y-0.5">
          <span className="text-body-md font-medium wrap-anywhere">{author.name ?? FORMER_MEMBER}</span>
          {!author.active && <StatusBadge>Inactive</StatusBadge>}
          <time dateTime={comment.createdOn} title={formatDateTime(comment.createdOn)} className="text-label-sm text-muted-foreground">
            {formatRelative(comment.createdOn)}
          </time>
          {comment.edited && (
            <span title={`Edited ${formatDateTime(comment.updatedOn)}`} className="text-label-sm text-muted-foreground">
              (edited)
            </span>
          )}
        </div>
        {editing ? (
          <CommentInput
            label="Edit comment"
            initial={comment.body}
            submitLabel="Save"
            pending={edit.isPending}
            error={edit.error}
            autoFocus
            onCancel={() => setEditing(false)}
            onSubmit={(body) => edit.mutate({ id: comment.id, body }, { onSuccess: () => setEditing(false) })}
          />
        ) : (
          <>
            <p className="mt-1 text-body-md whitespace-pre-wrap wrap-anywhere">{comment.body}</p>
            {(isAuthor || canDelete) && (
              <div className="mt-1 flex gap-3">
                {isAuthor && (
                  <button type="button" onClick={() => setEditing(true)} className={actionClasses}>
                    Edit<span className="sr-only"> comment</span>
                  </button>
                )}
                {canDelete && (
                  <button type="button" onClick={onDelete} className={cn(actionClasses, 'hover:text-destructive-surface-foreground')}>
                    Delete<span className="sr-only"> comment</span>
                  </button>
                )}
              </div>
            )}
          </>
        )}
      </div>
    </li>
  )
}

const actionClasses =
  'rounded-sm text-label-sm text-muted-foreground outline-none hover:text-foreground focus-visible:ring-2 focus-visible:ring-ring'

type CommentInputProps = {
  label: string
  placeholder?: string
  initial?: string
  submitLabel: string
  pending: boolean
  error: Error | null
  autoFocus?: boolean
  onCancel?: () => void
  /** Called with the trimmed text. `onDone` clears the field. */
  onSubmit: (body: string, onDone: () => void) => void
}

function CommentInput({ label, placeholder, initial = '', submitLabel, pending, error, autoFocus, onCancel, onSubmit }: CommentInputProps) {
  const id = useId()
  const [text, setText] = useState(initial)
  const body = text.trim()
  const canSubmit = body.length > 0 && !pending
  const message = toFormErrors(error, labels).fields.body

  function submit() {
    if (canSubmit) onSubmit(body, () => setText(''))
  }

  return (
    <div className="mt-2 space-y-2">
      <label htmlFor={id} className="sr-only">
        {label}
      </label>
      <Textarea
        id={id}
        value={text}
        maxLength={COMMENT_MAX_LENGTH}
        placeholder={placeholder}
        autoFocus={autoFocus}
        aria-invalid={message ? true : undefined}
        aria-describedby={message ? `${id}-error` : undefined}
        className="max-h-48 min-h-20"
        onChange={(event) => setText(event.target.value)}
        onKeyDown={(event) => {
          if (isSubmitKey(event)) {
            event.preventDefault()
            submit()
          } else if (event.key === 'Escape' && onCancel) {
            event.stopPropagation()
            onCancel()
          }
        }}
      />
      {message && (
        <p id={`${id}-error`} role="alert" className="text-label-sm text-destructive">
          {message}
        </p>
      )}
      <div className="flex items-center justify-end gap-2">
        {text.length >= COUNTER_FROM && (
          <span
            aria-live="polite"
            className={cn('mr-auto text-label-sm', text.length >= COMMENT_MAX_LENGTH ? 'text-destructive-surface-foreground' : 'text-muted-foreground')}
          >
            {text.length} / {COMMENT_MAX_LENGTH}
          </span>
        )}
        {onCancel && (
          <Button type="button" variant="outline" size="sm" onClick={onCancel}>
            Cancel
          </Button>
        )}
        <Button type="button" size="sm" disabled={!canSubmit} onClick={submit}>
          {pending && <LoaderCircle aria-hidden className="animate-spin" />}
          {submitLabel}
        </Button>
      </div>
    </div>
  )
}
