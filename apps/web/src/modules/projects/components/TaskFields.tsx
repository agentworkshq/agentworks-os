import { FormField } from '@/components/FormField'
import { SelectField } from '@/components/SelectField'
import { SelectItem } from '@/components/ui/select'
import { toFormErrors } from '@/lib/formErrors'
import { useTaskPermissions } from '../permissions'
import { formLabels, NONE, type TaskForm } from '../taskForm'
import { priorityLabels, statusLabels } from '../taskLabels'
import { useGoalOptions } from '../goalQueries'
import { useProductTeams, useTaskMembers } from '../taskQueries'
import { TASK_PRIORITIES, TASK_STATUSES, type Task } from '../tasksApi'

type TaskFieldsProps = {
  productId: number
  form: TaskForm
  onChange: (patch: Partial<TaskForm>) => void
  /** The error of the last attempt to save. */
  error: Error | null
  disabled?: boolean
  /** The task being edited, whose assignee stays selectable whatever their state. */
  task?: Task
}

/** The fields that a task is made of, as the dialog and the panel show them. */
export function TaskFields({ productId, form, onChange, error, disabled, task }: TaskFieldsProps) {
  const members = useTaskMembers()
  const teams = useProductTeams(productId)
  const goals = useGoalOptions(productId)
  const { managesAll, userId } = useTaskPermissions()
  const errors = toFormErrors(error, formLabels).fields

  const currentAssignee = task?.assignee
  // Administrators and leads may pick anyone who is active. Everybody else only themselves.
  const assignable = (members.data ?? []).filter(
    (member) => member.active && (managesAll || member.id === userId),
  )
  const hasCurrent = currentAssignee && assignable.some((member) => member.id === currentAssignee.id)

  // An archived goal takes no new tasks. The goal the task already has stays selectable whatever its state.
  const currentGoal = task?.goal
  const linkableGoals = (goals.data ?? []).filter((goal) => goal.status !== 'ARCHIVED' || goal.id === currentGoal?.id)
  const hasCurrentGoal = currentGoal && linkableGoals.some((goal) => goal.id === currentGoal.id)

  return (
    <fieldset disabled={disabled} className="min-w-0 space-y-4 disabled:opacity-90">
      <FormField
        label="Title"
        name="title"
        value={form.title}
        maxLength={200}
        autoFocus={!task}
        onValueChange={(title) => onChange({ title })}
        error={errors.title}
        placeholder="For example, add login with a magic link"
      />
      <div className="grid gap-4 sm:grid-cols-2">
        <SelectField
          label="Status"
          value={form.status}
          onValueChange={(status) => onChange({ status: status as TaskForm['status'] })}
          error={errors.status}
        >
          {TASK_STATUSES.map((status) => (
            <SelectItem key={status} value={status}>
              {statusLabels[status]}
            </SelectItem>
          ))}
        </SelectField>
        <SelectField
          label="Priority"
          value={form.priority}
          onValueChange={(priority) => onChange({ priority: priority as TaskForm['priority'] })}
          error={errors.priority}
        >
          {TASK_PRIORITIES.map((priority) => (
            <SelectItem key={priority} value={priority}>
              {priorityLabels[priority]}
            </SelectItem>
          ))}
        </SelectField>
        <SelectField
          label="Assignee"
          value={form.assignee}
          onValueChange={(assignee) => onChange({ assignee })}
          error={errors.assigneeId}
          hint={members.isError ? 'Could not be loaded' : undefined}
        >
          <SelectItem value={NONE}>Unassigned</SelectItem>
          {currentAssignee && !hasCurrent && (
            <SelectItem value={String(currentAssignee.id)}>
              {(currentAssignee.name ?? 'Former member') + (currentAssignee.active ? '' : ' (inactive)')}
            </SelectItem>
          )}
          {assignable.map((member) => (
            <SelectItem key={member.id} value={String(member.id)}>
              {member.name}
            </SelectItem>
          ))}
        </SelectField>
        <SelectField
          label="Team"
          value={form.team}
          onValueChange={(team) => onChange({ team })}
          error={errors.teamId}
          hint={teams.isError ? 'Could not be loaded' : undefined}
        >
          <SelectItem value={NONE}>No team</SelectItem>
          {(teams.data ?? []).map((team) => (
            <SelectItem key={team.id} value={String(team.id)}>
              {team.name}
            </SelectItem>
          ))}
        </SelectField>
        <SelectField
          label="Goal"
          value={form.goal}
          onValueChange={(goal) => onChange({ goal })}
          error={errors.goalId}
          hint={goals.isError ? 'Could not be loaded' : undefined}
        >
          <SelectItem value={NONE}>No goal</SelectItem>
          {currentGoal && !hasCurrentGoal && <SelectItem value={String(currentGoal.id)}>{currentGoal.title}</SelectItem>}
          {linkableGoals.map((goal) => (
            <SelectItem key={goal.id} value={String(goal.id)}>
              {goal.title}
            </SelectItem>
          ))}
        </SelectField>
      </div>
      <FormField
        label="Due date"
        name="dueDate"
        type="date"
        hint="Optional"
        value={form.dueDate}
        onValueChange={(dueDate) => onChange({ dueDate })}
        error={errors.dueDate}
      />
      <FormField
        multiline
        label="Description"
        name="description"
        hint="Optional"
        value={form.description}
        maxLength={10000}
        onValueChange={(description) => onChange({ description })}
        error={errors.description}
      />
    </fieldset>
  )
}
