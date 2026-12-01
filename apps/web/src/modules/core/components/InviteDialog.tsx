import { useState } from 'react'
import { FormDialog } from '@/components/FormDialog'
import { FormField } from '@/components/FormField'
import { SelectField } from '@/components/SelectField'
import { SelectGroup, SelectItem, SelectLabel } from '@/components/ui/select'
import { toFormErrors } from '@/lib/formErrors'
import { useTeamOptions } from '@/modules/projects/queries'
import type { Role } from '../api'
import { useCreateInvite } from '../queries'
import { roleLabels } from '../roles'

type InviteDialogProps = {
  orgName: string
  onClose: () => void
}

const labels = { email: 'Email', role: 'Role', teamId: 'Team' }
const roles: Role[] = ['ADMIN', 'LEAD', 'MEMBER']
const NO_TEAM = 'none'

export function InviteDialog({ orgName, onClose }: InviteDialogProps) {
  const [email, setEmail] = useState('')
  const [role, setRole] = useState<Role>('MEMBER')
  const [team, setTeam] = useState(NO_TEAM)
  const teams = useTeamOptions()
  const create = useCreateInvite(Object.keys(labels))
  const errors = toFormErrors(create.error, labels).fields

  function submit() {
    const teamId = team === NO_TEAM ? undefined : Number(team)
    create.mutate({ email, role, teamId }, { onSuccess: onClose })
  }

  return (
    <FormDialog
      title="Invite member"
      description={`Send an invitation email to join ${orgName}.`}
      submitLabel="Send invite"
      pending={create.isPending}
      onClose={onClose}
      onSubmit={submit}
    >
      <FormField
        label="Email address"
        name="email"
        type="email"
        autoComplete="off"
        placeholder="name@company.com"
        value={email}
        onValueChange={setEmail}
        error={errors.email}
      />
      <SelectField label="Role" value={role} onValueChange={(value) => setRole(value as Role)} error={errors.role}>
        {roles.map((option) => (
          <SelectItem key={option} value={option}>
            {roleLabels[option]}
          </SelectItem>
        ))}
      </SelectField>
      <div>
        <SelectField label="Team" hint="Optional" value={team} onValueChange={setTeam} error={errors.teamId}>
          <SelectItem value={NO_TEAM}>No team</SelectItem>
          {teams.data?.map((group) => (
            <SelectGroup key={group.productId}>
              <SelectLabel>{group.productName}</SelectLabel>
              {group.teams.map((option) => (
                <SelectItem key={option.id} value={option.id.toString()}>
                  {option.name}
                </SelectItem>
              ))}
            </SelectGroup>
          ))}
        </SelectField>
        {teams.isError && (
          <p role="alert" className="mt-1.5 text-label-sm text-destructive">
            The teams could not be loaded. {teams.error.message}
          </p>
        )}
      </div>
    </FormDialog>
  )
}
