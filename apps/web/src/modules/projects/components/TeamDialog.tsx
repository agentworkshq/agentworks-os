import { useId, useState } from 'react'
import { FormDialog } from '@/components/FormDialog'
import { FormField } from '@/components/FormField'
import { Label } from '@/components/ui/label'
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select'
import { toFormErrors } from '@/lib/formErrors'
import type { Team } from '../api'
import { memberName, roleLabels } from '../members'
import { useOrgMembers, useSaveTeam } from '../queries'

type TeamDialogProps = {
  productId: number
  /** Absent when a new team is created. */
  team?: Team
  onClose: () => void
}

const labels = { name: 'Name', description: 'Description' }
const NO_LEAD = 'none'

export function TeamDialog({ productId, team, onClose }: TeamDialogProps) {
  const [name, setName] = useState(team?.name ?? '')
  const [description, setDescription] = useState(team?.description ?? '')
  const [lead, setLead] = useState(team?.leadUserId?.toString() ?? NO_LEAD)
  const leadId = useId()
  const members = useOrgMembers()
  const save = useSaveTeam(productId, team?.id)
  const errors = toFormErrors(save.error, labels).fields

  // The current lead stays selectable even when the list of members does not contain them.
  const currentLead = team?.leadUserId
  const missingLead =
    currentLead != null && !members.data?.items.some((member) => member.id === currentLead) ? currentLead : null

  function submit() {
    const leadUserId = lead === NO_LEAD ? null : Number(lead)
    save.mutate({ name, description, leadUserId }, { onSuccess: onClose })
  }

  return (
    <FormDialog
      title={team ? 'Edit team' : 'Create new team'}
      description="A team works on this product."
      submitLabel={team ? 'Save changes' : 'Create team'}
      pending={save.isPending}
      onClose={onClose}
      onSubmit={submit}
    >
      <FormField label="Team name" name="name" value={name} onValueChange={setName} error={errors.name} />
      <FormField
        multiline
        label="Description"
        name="description"
        hint="Optional"
        value={description}
        onValueChange={setDescription}
        error={errors.description}
      />
      <div>
        <div className="mb-1.5 flex items-center justify-between gap-2">
          <Label htmlFor={leadId} className="text-label-sm font-semibold tracking-wider uppercase">
            Lead
          </Label>
          <span className="text-label-sm font-normal text-muted-foreground">Optional</span>
        </div>
        <Select value={lead} onValueChange={setLead}>
          <SelectTrigger id={leadId} className="w-full">
            <SelectValue />
          </SelectTrigger>
          <SelectContent position="popper">
            <SelectItem value={NO_LEAD}>No lead</SelectItem>
            {missingLead !== null && (
              <SelectItem value={missingLead.toString()}>
                {members.data ? memberName(missingLead, members.data) : 'Current lead'}
              </SelectItem>
            )}
            {members.data?.items.map((member) => (
              <SelectItem key={member.id} value={member.id.toString()}>
                {member.name} ({roleLabels[member.role]})
              </SelectItem>
            ))}
          </SelectContent>
        </Select>
        {members.isError && (
          <p role="alert" className="mt-1.5 text-label-sm text-destructive">
            The members could not be loaded. {members.error.message}
          </p>
        )}
      </div>
    </FormDialog>
  )
}
