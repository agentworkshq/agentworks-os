import { apiRequest } from '@/lib/api'

export type Role = 'ADMIN' | 'LEAD' | 'MEMBER'

export type CurrentUser = {
  user: { id: number; name: string; email: string }
  organization: { id: number; name: string; slug: string }
  role: Role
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

export async function logOut() {
  await apiRequest<void>('/api/auth/logout', { method: 'POST' })
}
