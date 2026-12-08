import { apiRequest, fetchPage } from '@/lib/api'
import type { Page } from '@/lib/types'

export type Role = 'ADMIN' | 'LEAD' | 'MEMBER'

export type CurrentUser = {
  user: { id: number; name: string; email: string }
  /** Null, like the role, for someone who belongs to no organization. */
  organization: { id: number; name: string; slug: string } | null
  role: Role | null
}

export type LoginInput = {
  email: string
  password: string
}

export type SignupInput = LoginInput & {
  name: string
  orgName: string
}

export async function fetchCurrentUser(signal?: AbortSignal) {
  return (await apiRequest<CurrentUser>('/api/auth/me', { signal })).data
}

export async function logIn(input: LoginInput) {
  return (await apiRequest<CurrentUser>('/api/auth/login', { method: 'POST', body: input })).data
}

/** Creates the account. It does not start a session. */
export async function signUp(input: SignupInput) {
  return (await apiRequest<CurrentUser>('/api/auth/signup', { method: 'POST', body: input })).data
}

export type PublicConfig = { signupEnabled: boolean }

export async function fetchPublicConfig(signal?: AbortSignal) {
  return (await apiRequest<PublicConfig>('/api/public/config', { signal })).data
}

/** Succeeds whether or not an account has the address. */
export async function requestPasswordReset(email: string) {
  await apiRequest<void>('/api/auth/forgot-password', { method: 'POST', body: { email } })
}

export async function resetPassword(input: { token: string; password: string }) {
  await apiRequest<void>('/api/auth/reset-password', { method: 'POST', body: input })
}

export async function logOut() {
  await apiRequest<void>('/api/auth/logout', { method: 'POST' })
}

export type Member = {
  userId: number
  name: string
  email: string
  role: Role
  active: boolean
}

/** The user id may arrive as `id`, and a list that only holds active members may leave out the flag. */
type MemberPayload = Omit<Member, 'userId' | 'active'> &
  Partial<Pick<Member, 'userId' | 'active'>> & { id?: number }

export async function changeMemberRole(userId: number, role: Role) {
  await apiRequest<unknown>(`/api/members/${userId}/role`, { method: 'PATCH', body: { role } })
}

export async function changeMemberStatus(userId: number, active: boolean) {
  await apiRequest<unknown>(`/api/members/${userId}/status`, { method: 'PATCH', body: { active } })
}

export async function removeMember(userId: number) {
  await apiRequest<void>(`/api/members/${userId}`, { method: 'DELETE' })
}

export async function fetchMembers(page: number, size: number, signal?: AbortSignal): Promise<Page<Member>> {
  const { items, metadata } = await fetchPage<MemberPayload>('/api/members', page, size, signal)
  return {
    items: items.map(({ id, userId, name, email, role, active = true }) => ({
      userId: (userId ?? id)!,
      name,
      email,
      role,
      active,
    })),
    metadata,
  }
}
