import { ConfirmDialog } from '@/components/ConfirmDialog'
import { useDeleteTask } from '../taskQueries'
import type { Task } from '../tasksApi'

type DeleteTaskDialogProps = {
  task: Pick<Task, 'id' | 'title'>
  onDeleted?: () => void
  onClose: () => void
}

/** Asks before deleting. It closes after a refusal too, whose reason is shown as a notification. */
export function DeleteTaskDialog({ task, onDeleted, onClose }: DeleteTaskDialogProps) {
  const remove = useDeleteTask()

  return (
    <ConfirmDialog
      open
      onOpenChange={(open) => !open && onClose()}
      title="Delete task?"
      description={`"${task.title}" will be deleted.`}
      confirmLabel="Delete task"
      destructive
      pending={remove.isPending}
      onConfirm={() => remove.mutate(task.id, { onSuccess: onDeleted, onSettled: onClose })}
    />
  )
}
