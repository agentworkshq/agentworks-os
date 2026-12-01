import { keepPreviousData, useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useLocation, useNavigate } from 'react-router'
import { toast } from 'sonner'
import { ApiException } from '@/lib/api'
import { fetchMembers } from './api'
import { currentUserKey } from './auth'
import * as api from './invitesApi'

const LIST_PAGE_SIZE = 10

const keys = {
  members: (page: number) => ['members', page] as const,
  invites: ['invites'] as const,
  invitePage: (page: number) => ['invites', page] as const,
  inviteInfo: 'inviteInfo',
}

export function useMembers(page: number) {
  return useQuery({
    queryKey: keys.members(page),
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
  return () => queryClient.invalidateQueries({ queryKey: keys.invites })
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
      if (!shownByForm) toast.error(error.message)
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
      toast.error(error.message)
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
      toast.error(error.message)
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
