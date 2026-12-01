import { apiRequest, fetchPage } from '@/lib/api'
import type { CurrentUser, Role } from './api'

export type InviteStatus = 'PENDING' | 'ACCEPTED' | 'EXPIRED' | 'REVOKED'

export type Invite = {
  id: number
  email: string
  role: Role
  teamId: number | null
  status: InviteStatus
  expiresAt: string
  acceptedAt: string | null
  createdOn: string
}

export type InviteInput = {
  email: string
  role: Role
  teamId?: number
}

/** What the holder of an invite link may know about it. */
export type InviteInfo = {
  email: string
  orgName: string
  role: Role
  userExists: boolean
  hasActiveOrganization?: boolean
}

export type AcceptInviteInput = {
  token: string
  /** Needed, like the password, only by someone who has no account yet. */
  name?: string
  password?: string
}

type Delivery = { emailSent: boolean }

export const fetchInvites = (page: number, size: number, signal?: AbortSignal) =>
  fetchPage<Invite>('/api/invites', page, size, signal)

async function deliver(path: string, body?: InviteInput) {
  const { data, metadata } = await apiRequest<Invite, Delivery>(path, { method: 'POST', body })
  return { invite: data, emailSent: metadata?.emailSent !== false }
}

export const createInvite = (input: InviteInput) => deliver('/api/invites', input)

export const resendInvite = (id: number) => deliver(`/api/invites/${id}/resend`)

export const revokeInvite = async (id: number) => {
  await apiRequest<void>(`/api/invites/${id}`, { method: 'DELETE' })
}

export const fetchInviteInfo = async (token: string, signal?: AbortSignal) =>
  (await apiRequest<InviteInfo>(`/api/invites/info?token=${encodeURIComponent(token)}`, { signal })).data

export const acceptInvite = async (input: AcceptInviteInput) =>
  (await apiRequest<CurrentUser>('/api/invites/accept', { method: 'POST', body: input })).data
