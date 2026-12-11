import { Search } from 'lucide-react'
import { type ReactNode, useEffect, useId, useState } from 'react'
import { Input } from '@/components/ui/input'
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select'
import type { Team } from '../api'
import type { Goal } from '../goalsApi'
import { priorityLabels, statusLabels } from '../taskLabels'
import { useTaskMembers } from '../taskQueries'
import { TASK_PRIORITIES, TASK_STATUSES, type TaskFilters, type TaskPriority, type TaskStatus } from '../tasksApi'

const ALL = 'all'
const OVERDUE = 'overdue'

type TaskFilterBarProps = {
  filters: TaskFilters
  onChange: (change: {
    search?: string
    status?: TaskStatus | null
    priority?: TaskPriority | null
    assigneeId?: number | null
    teamId?: number | null
    goalId?: number | null
    overdue?: boolean
  }) => void
  /** Offers the assignee filter. */
  withAssignee?: boolean
  /** The teams to filter by. Without any the team filter is not offered. */
  teams?: Team[]
  /** The goals to filter by. Without any the goal filter is not offered. */
  goals?: Goal[]
  /** The control that sits at the end of the row. */
  children?: ReactNode
}

export function TaskFilterBar({ filters, onChange, withAssignee, teams, goals, children }: TaskFilterBarProps) {
  const members = useTaskMembers()

  return (
    <div className="flex flex-wrap items-center gap-3">
      <SearchBox value={filters.search} onCommit={(search) => onChange({ search })} />
      <FilterSelect
        label="Status"
        value={filters.status ?? ALL}
        onChange={(value) => onChange({ status: value === ALL ? null : (value as TaskStatus) })}
        allLabel="All statuses"
        options={TASK_STATUSES.map((status) => ({ value: status, label: statusLabels[status] }))}
      />
      <FilterSelect
        label="Priority"
        value={filters.priority ?? ALL}
        onChange={(value) => onChange({ priority: value === ALL ? null : (value as TaskPriority) })}
        allLabel="All priorities"
        options={TASK_PRIORITIES.map((priority) => ({ value: priority, label: priorityLabels[priority] }))}
      />
      {withAssignee && (
        <FilterSelect
          label="Assignee"
          value={filters.assigneeId === null ? ALL : String(filters.assigneeId)}
          onChange={(value) => onChange({ assigneeId: value === ALL ? null : Number(value) })}
          allLabel="All assignees"
          options={(members.data ?? []).map((member) => ({
            value: String(member.id),
            label: member.active ? member.name : `${member.name} (inactive)`,
          }))}
          // An assignee in the address that the list of members lacks stays visible.
          extra={filters.assigneeId !== null && !members.data?.some((member) => member.id === filters.assigneeId)
            ? { value: String(filters.assigneeId), label: 'Selected assignee' }
            : undefined}
        />
      )}
      {teams && (
        <FilterSelect
          label="Team"
          value={filters.teamId === null ? ALL : String(filters.teamId)}
          onChange={(value) => onChange({ teamId: value === ALL ? null : Number(value) })}
          allLabel="All teams"
          options={teams.map((team) => ({ value: String(team.id), label: team.name }))}
          extra={filters.teamId !== null && !teams.some((team) => team.id === filters.teamId)
            ? { value: String(filters.teamId), label: 'Selected team' }
            : undefined}
        />
      )}
      {goals && <GoalFilter goals={goals} goalId={filters.goalId} onChange={(goalId) => onChange({ goalId })} />}
      <FilterSelect
        label="Due date"
        value={filters.overdue ? OVERDUE : ALL}
        onChange={(value) => onChange({ overdue: value === OVERDUE })}
        allLabel="Any due date"
        options={[{ value: OVERDUE, label: 'Overdue' }]}
      />
      {children && <div className="ml-auto">{children}</div>}
    </div>
  )
}

/** The "All goals" select. It is the only filter that the board endpoint takes. */
export function GoalFilter({
  goals,
  goalId,
  onChange,
}: {
  goals: Goal[]
  goalId: number | null
  onChange: (goalId: number | null) => void
}) {
  return (
    <FilterSelect
      label="Goal"
      value={goalId === null ? ALL : String(goalId)}
      onChange={(value) => onChange(value === ALL ? null : Number(value))}
      allLabel="All goals"
      options={goals.map((goal) => ({ value: String(goal.id), label: goal.title }))}
      // A goal in the address that the list lacks stays visible.
      extra={goalId !== null && !goals.some((goal) => goal.id === goalId) ? { value: String(goalId), label: 'Selected goal' } : undefined}
    />
  )
}

type FilterSelectProps = {
  label: string
  value: string
  onChange: (value: string) => void
  allLabel: string
  options: { value: string; label: string }[]
  extra?: { value: string; label: string }
}

function FilterSelect({ label, value, onChange, allLabel, options, extra }: FilterSelectProps) {
  return (
    <Select value={value} onValueChange={onChange}>
      <SelectTrigger aria-label={`Filter by ${label.toLowerCase()}`} className="min-w-40 max-w-64">
        <SelectValue />
      </SelectTrigger>
      <SelectContent position="popper">
        <SelectItem value={ALL}>{allLabel}</SelectItem>
        {extra && <SelectItem value={extra.value}>{extra.label}</SelectItem>}
        {options.map((option) => (
          <SelectItem key={option.value} value={option.value}>
            {option.label}
          </SelectItem>
        ))}
      </SelectContent>
    </Select>
  )
}

const SEARCH_DELAY_MS = 300

/** A search field that reports what was typed once the typing has paused. */
export function SearchBox({ value, onCommit }: { value: string; onCommit: (search: string) => void }) {
  const id = useId()
  const [draft, setDraft] = useState(value)
  const [seen, setSeen] = useState(value)
  // The address changed from elsewhere, for example by clearing the filters.
  if (value !== seen) {
    setSeen(value)
    setDraft(value)
  }

  useEffect(() => {
    if (draft === value) return
    const timer = setTimeout(() => onCommit(draft), SEARCH_DELAY_MS)
    return () => clearTimeout(timer)
  }, [draft, value, onCommit])

  return (
    <div className="relative w-full sm:w-72">
      <label htmlFor={id} className="sr-only">
        Search tasks
      </label>
      <Search aria-hidden className="pointer-events-none absolute top-1/2 left-3 size-4 -translate-y-1/2 text-muted-foreground" />
      <Input
        id={id}
        type="search"
        value={draft}
        maxLength={200}
        placeholder="Search tasks…"
        className="pl-9"
        onChange={(event) => setDraft(event.target.value)}
      />
    </div>
  )
}
