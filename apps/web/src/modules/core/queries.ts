import { keepPreviousData, useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useLocation, useNavigate } from 'react-router'
import { toast } from 'sonner'
import { ApiException } from '@/lib/api'
import { toastError } from '@/lib/notify'
import { activityKey, overviewKey } from '@/lib/queryKeys'
import { memberDirectoryKeys } from '@/modules/projects/queries'
import { changeMemberRole, changeMemberStatus, fetchMembers, removeMember, type Member, type Role } from './api'
import { fetchActivity } from './activityApi'
import { currentUserKey } from './auth'
import * as api from './invitesApi'

const LIST_PAGE_SIZE = 10
/** How many entries the dashboard lists. */
const RECENT_COUNT = 5

const keys = {
  members: ['members'] as const,
  memberPage: (page: number) => ['members', page] as const,
  invites: ['invites'] as const,
  invitePage: (page: number) => ['invites', page] as const,
  recentInvites: ['invites', 'recent'] as const,
  activityPage: (page: number) => [...activityKey, page] as const,
  recentActivity: [...activityKey, 'recent'] as const,
  inviteInfo: 'inviteInfo',
}

/** Reloads what a change to the members, the invites or the activity of the organization touches. */
function useReloadOrganization() {
  const queryClient = useQueryClient()
  return () =>
    Promise.all(
      [keys.members, keys.invites, overviewKey, activityKey, ...memberDirectoryKeys].map((queryKey) =>
        queryClient.invalidateQueries({ queryKey }),
      ),
    )
}

export function useActivity(page: number, enabled: boolean) {
  return useQuery({
    queryKey: keys.activityPage(page),
    queryFn: ({ signal }) => fetchActivity(page, LIST_PAGE_SIZE, signal),
    placeholderData: keepPreviousData,
    enabled,
  })
}

export function useRecentActivity(enabled: boolean) {
  return useQuery({
    queryKey: keys.recentActivity,
    queryFn: ({ signal }) => fetchActivity(0, RECENT_COUNT, signal),
    enabled,
  })
}

export function useRecentInvites(enabled: boolean) {
  return useQuery({
    queryKey: keys.recentInvites,
    queryFn: ({ signal }) => api.fetchInvites(0, RECENT_COUNT, signal),
    enabled,
  })
}

type MembersSnapshot = [readonly unknown[], { items: Member[] } | undefined][]

/** The role is shown at once, and put back if the server refuses the change. */
export function useChangeMemberRole() {
  const queryClient = useQueryClient()
  const reload = useReloadOrganization()
  return useMutation({
    mutationFn: ({ userId, role }: { userId: number; role: Role }) => changeMemberRole(userId, role),
    onMutate: async ({ userId, role }) => {
      await queryClient.cancelQueries({ queryKey: keys.members })
      const snapshot: MembersSnapshot = queryClient.getQueriesData<{ items: Member[] }>({ queryKey: keys.members })
      queryClient.setQueriesData<{ items: Member[] }>({ queryKey: keys.members }, (page) =>
        page && {
          ...page,
          items: page.items.map((member) => (member.userId === userId ? { ...member, role } : member)),
        },
      )
      return { snapshot }
    },
    onSuccess: () => {
      toast.success('Role updated')
    },
    onError: (error, _input, context) => {
      context?.snapshot.forEach(([queryKey, data]) => queryClient.setQueryData(queryKey, data))
      toastError(error)
    },
    onSettled: reload,
  })
}

export function useChangeMemberStatus() {
  const reload = useReloadOrganization()
  return useMutation({
    mutationFn: ({ userId, active }: { userId: number; active: boolean }) => changeMemberStatus(userId, active),
    onSuccess: (_data, { active }) => {
      toast.success(active ? 'Member reactivated' : 'Member deactivated')
    },
    onError: (error) => toastError(error),
    onSettled: reload,
  })
}

export function useRemoveMember() {
  const reload = useReloadOrganization()
  return useMutation({
    mutationFn: removeMember,
    onSuccess: () => {
      toast.success('Member removed')
    },
    onError: (error) => toastError(error),
    onSettled: reload,
  })
}

export function useMembers(page: number) {
  return useQuery({
    queryKey: keys.memberPage(page),
    queryFn: ({ signal }) => fetchMembers(page, LIST_PAGE_SIZE, signal),
    placeholderData: keepPreviousData,
  })
}

export function useInvites(page: number) {
  return useQuery({
    queryKey: keys.invitePage(page),
    queryFn: ({ signal }) => api.fetchInvites(page, LIST_PAGE_SIZE, signal),
    placeholderData: keepPreviousData,
  })
}

function reportDelivery({ invite, emailSent }: { invite: api.Invite; emailSent: boolean }, success: string) {
  toast.success(success)
  if (!emailSent) {
    toast.warning(`The email to ${invite.email} could not be sent. Use Resend on the Invites tab to try again.`)
  }
}

/** Reloads the invites after a change, failed ones included: they often mean the list is out of date. */
function useReloadInvites() {
  const queryClient = useQueryClient()
  return () =>
    Promise.all(
      [keys.invites, overviewKey, activityKey].map((queryKey) => queryClient.invalidateQueries({ queryKey })),
    )
}

/** The form shows the messages that belong to its fields, so only other problems become a toast. */
export function useCreateInvite(fields: readonly string[]) {
  const reload = useReloadInvites()
  return useMutation({
    mutationFn: api.createInvite,
    onSuccess: (delivery) => reportDelivery(delivery, 'Invite created'),
    onError: (error) => {
      const errors = error instanceof ApiException ? error.errors : []
      const shownByForm = errors.length > 0 && errors.every(({ field }) => fields.includes(field))
      if (!shownByForm) toastError(error)
    },
    onSettled: reload,
  })
}

export function useResendInvite() {
  const reload = useReloadInvites()
  return useMutation({
    mutationFn: api.resendInvite,
    onSuccess: (delivery) => reportDelivery(delivery, 'Invite renewed'),
    onError: (error) => {
      toastError(error)
    },
    onSettled: reload,
  })
}

export function useRevokeInvite() {
  const reload = useReloadInvites()
  return useMutation({
    mutationFn: api.revokeInvite,
    onSuccess: () => {
      toast.success('Invite revoked')
    },
    onError: (error) => {
      toastError(error)
    },
    onSettled: reload,
  })
}

/** The token is not part of the cache key, and the answer is dropped as soon as the page is left. */
export function useInviteInfo(token: string) {
  const { key } = useLocation()
  return useQuery({
    queryKey: [keys.inviteInfo, key],
    queryFn: ({ signal }) => api.fetchInviteInfo(token, signal),
    enabled: token !== '',
    staleTime: Infinity,
    gcTime: 0,
  })
}

export function useAcceptInvite() {
  const queryClient = useQueryClient()
  const navigate = useNavigate()
  return useMutation({
    mutationFn: api.acceptInvite,
    // The input holds the token, so it is not kept after the page is left.
    gcTime: 0,
    onSuccess: async ({ organization }) => {
      // Everything loaded earlier is out of date. The open invite stays until the page is left, as
      // asking for a used invite again would only report it as invalid.
      queryClient.removeQueries({
        predicate: ({ queryKey }) => queryKey[0] !== currentUserKey[0] && queryKey[0] !== keys.inviteInfo,
      })
      await queryClient.invalidateQueries({ queryKey: currentUserKey })
      toast.success(organization ? `You joined ${organization.name}` : 'Invite accepted')
      await navigate('/dashboard', { replace: true })
    },
  })
}
