import { ConfirmDialog } from '@/components/ConfirmDialog'
import { useDeleteGoal } from '../goalQueries'
import type { Goal } from '../goalsApi'

type DeleteGoalDialogProps = {
  goal: Pick<Goal, 'id' | 'title'>
  onDeleted?: () => void
  onClose: () => void
}

/** Asks before deleting. The tasks of the goal stay, without a goal. */
export function DeleteGoalDialog({ goal, onDeleted, onClose }: DeleteGoalDialogProps) {
  const remove = useDeleteGoal()

  return (
    <ConfirmDialog
      open
      onOpenChange={(open) => !open && onClose()}
      title="Delete goal?"
      description={`"${goal.title}" will be deleted. Its tasks are kept and no longer belong to a goal.`}
      confirmLabel="Delete goal"
      destructive
      pending={remove.isPending}
      onConfirm={() => remove.mutate(goal.id, { onSuccess: onDeleted, onSettled: onClose })}
    />
  )
}
