import { useState } from 'react'
import { FormDialog } from '@/components/FormDialog'
import { FormField } from '@/components/FormField'
import { SelectField } from '@/components/SelectField'
import { SelectItem } from '@/components/ui/select'
import { toFormErrors } from '@/lib/formErrors'
import { useCurrentUser } from '@/modules/core/auth'
import { emptyGoalForm, formFromGoal, type GoalForm, goalFormLabels, goalInputFromForm, startAfterDue } from '../goalForm'
import { goalStatusLabels } from '../goalLabels'
import { useSaveGoal } from '../goalQueries'
import { GOAL_STATUSES, type Goal } from '../goalsApi'
import { NONE } from '../taskForm'
import { useTaskMembers } from '../taskQueries'

type GoalDialogProps = {
  productId: number
  /** The goal to change. Without one the dialog creates a goal. */
  goal?: Goal
  onClose: () => void
}

const DATE_ORDER_MESSAGE = 'Due date must not be before the start date.'

export function GoalDialog({ productId, goal, onClose }: GoalDialogProps) {
  const { data: current } = useCurrentUser()
  const [form, setForm] = useState<GoalForm>(() => (goal ? formFromGoal(goal) : emptyGoalForm(current?.user.id)))
  const [submitted, setSubmitted] = useState(false)
  const members = useTaskMembers()
  const save = useSaveGoal(productId, goal?.id)
  const errors = toFormErrors(save.error, goalFormLabels).fields
  const change = (patch: Partial<GoalForm>) => setForm((previous) => ({ ...previous, ...patch }))

  // The owner has to be an active member. The current owner stays selectable whatever their state.
  const owner = goal?.owner
  const owners = (members.data ?? []).filter((member) => member.active)
  const hasCurrentOwner = owner && owners.some((member) => member.id === owner.id)
  const dateError = submitted && startAfterDue(form) ? DATE_ORDER_MESSAGE : undefined

  function submit() {
    setSubmitted(true)
    if (startAfterDue(form)) return
    save.mutate(goalInputFromForm(form), { onSuccess: onClose })
  }

  return (
    <FormDialog
      title={goal ? 'Edit goal' : 'New goal'}
      description={goal ? 'Change what the goal is about, who owns it and when it is due.' : 'Name what the product should reach, then link tasks to it.'}
      submitLabel={goal ? 'Save changes' : 'Create goal'}
      pending={save.isPending}
      onClose={onClose}
      onSubmit={submit}
    >
      <FormField
        label="Title"
        name="title"
        value={form.title}
        maxLength={200}
        autoFocus={!goal}
        onValueChange={(title) => change({ title })}
        error={errors.title}
        placeholder="For example, launch self-serve billing"
      />
      <FormField
        multiline
        label="Description"
        name="description"
        hint="Optional"
        value={form.description}
        maxLength={5000}
        onValueChange={(description) => change({ description })}
        error={errors.description}
        placeholder="Describe the goal, its key outcomes and its scope"
      />
      <div className="grid gap-4 sm:grid-cols-2">
        <SelectField
          label="Owner"
          value={form.owner}
          onValueChange={(next) => change({ owner: next })}
          error={errors.ownerId}
          hint={members.isError ? 'Could not be loaded' : undefined}
        >
          <SelectItem value={NONE}>No owner</SelectItem>
          {owner && !hasCurrentOwner && (
            <SelectItem value={String(owner.id)}>
              {(owner.name ?? 'Former member') + (owner.active ? '' : ' (inactive)')}
            </SelectItem>
          )}
          {owners.map((member) => (
            <SelectItem key={member.id} value={String(member.id)}>
              {member.name}
            </SelectItem>
          ))}
        </SelectField>
        {goal && (
          <SelectField
            label="Status"
            value={form.status}
            onValueChange={(status) => change({ status: status as GoalForm['status'] })}
            error={errors.status}
          >
            {GOAL_STATUSES.map((status) => (
              <SelectItem key={status} value={status}>
                {goalStatusLabels[status]}
              </SelectItem>
            ))}
          </SelectField>
        )}
        <FormField
          label="Start date"
          name="startDate"
          type="date"
          hint="Optional"
          value={form.startDate}
          onValueChange={(startDate) => change({ startDate })}
          error={errors.startDate}
        />
        <FormField
          label="Due date"
          name="dueDate"
          type="date"
          hint="Optional"
          value={form.dueDate}
          min={form.startDate || undefined}
          onValueChange={(dueDate) => change({ dueDate })}
          error={dateError ?? errors.dueDate}
        />
      </div>
    </FormDialog>
  )
}
