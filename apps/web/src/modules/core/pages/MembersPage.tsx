import { UserPlus } from 'lucide-react'
import { useState } from 'react'
import { useSearchParams } from 'react-router'
import { PageHeader } from '@/components/PageHeader'
import { Button } from '@/components/ui/button'
import { Tabs, TabsContent, TabsList, TabsTrigger } from '@/components/ui/tabs'
import { useCurrentUser } from '../auth'
import { InviteDialog } from '../components/InviteDialog'
import { InvitesTab } from '../components/InvitesTab'
import { MembersTab } from '../components/MembersTab'

export function MembersPage() {
  const { data } = useCurrentUser()
  const [searchParams, setSearchParams] = useSearchParams()
  const [inviting, setInviting] = useState(false)
  // This only decides what is shown: the API enforces who may invite.
  const isAdmin = data?.role === 'ADMIN'
  const tab = isAdmin && searchParams.get('tab') === 'invites' ? 'invites' : 'members'

  const inviteButton = (
    <Button size="lg" onClick={() => setInviting(true)}>
      <UserPlus aria-hidden />
      Invite member
    </Button>
  )

  return (
    <div className="space-y-page-md">
      <PageHeader title="Members" description="The people in your organization." actions={isAdmin && inviteButton} />

      {/* Changing the tab drops the page number, so each tab starts on its first page. */}
      <Tabs value={tab} onValueChange={(next) => setSearchParams(next === 'members' ? {} : { tab: next })}>
        <TabsList aria-label="Members and invites">
          <TabsTrigger value="members">Members</TabsTrigger>
          {isAdmin && <TabsTrigger value="invites">Invites</TabsTrigger>}
        </TabsList>
        <TabsContent value="members">
          <MembersTab />
        </TabsContent>
        {isAdmin && (
          <TabsContent value="invites">
            <InvitesTab inviteButton={inviteButton} />
          </TabsContent>
        )}
      </Tabs>

      {isAdmin && inviting && (
        <InviteDialog orgName={data.organization?.name ?? 'your organization'} onClose={() => setInviting(false)} />
      )}
    </div>
  )
}
