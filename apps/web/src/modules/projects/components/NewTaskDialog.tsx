import { useState } from 'react'
import { FormDialog } from '@/components/FormDialog'
import { emptyForm, inputFromForm, type TaskForm } from '../taskForm'
import { useCreateTask } from '../taskQueries'
import type { TaskStatus } from '../tasksApi'
import { TaskFields } from './TaskFields'

type NewTaskDialogProps = {
  productId: number
  /** The status the new task starts with. */
  status: TaskStatus
  onClose: () => void
}

export function NewTaskDialog({ productId, status, onClose }: NewTaskDialogProps) {
  const [form, setForm] = useState<TaskForm>(() => emptyForm(status))
  const create = useCreateTask(productId)

  return (
    <FormDialog
      title="New task"
      description="It is added to the end of its column."
      submitLabel="Create task"
      pending={create.isPending}
      onClose={onClose}
      onSubmit={() => create.mutate(inputFromForm(form), { onSuccess: onClose })}
    >
      <TaskFields
        productId={productId}
        form={form}
        onChange={(patch) => setForm((current) => ({ ...current, ...patch }))}
        error={create.error}
      />
    </FormDialog>
  )
}
