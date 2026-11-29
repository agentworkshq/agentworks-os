import { apiRequest } from '@/lib/api'
import type { PageMetadata } from '@/lib/types'
import type { Role } from '@/modules/core/api'

/** The largest page the API serves. */
const MAX_PAGE_SIZE = 100
export const LIST_PAGE_SIZE = 10

export type Product = {
  id: number
  name: string
  description: string | null
  createdOn: string
  updatedOn: string
}

export type Team = {
  id: number
  productId: number
  name: string
  description: string | null
  leadUserId: number | null
  createdOn: string
  updatedOn: string
}

export type TeamRole = 'LEAD' | 'MEMBER'

export type TeamMember = {
  id: number
  teamId: number
  userId: number
  /** Null once the person is no longer an active member of the organization. */
  userName: string | null
  userEmail: string | null
  role: TeamRole
  createdOn: string
}

/** A person of the organization. The id is the user's id. */
export type OrgMember = {
  id: number
  name: string
  email: string
  role: Role
}

export type Page<T> = {
  items: T[]
  metadata: PageMetadata
}

export type ProductInput = {
  name: string
  description: string
}

export type TeamInput = ProductInput & {
  leadUserId: number | null
}

async function fetchPage<T>(path: string, page: number, size: number, signal?: AbortSignal): Promise<Page<T>> {
  const { data, metadata } = await apiRequest<T[]>(`${path}?page=${page}&size=${size}`, { signal })
  return {
    items: data,
    metadata: metadata ?? { currentPage: page, pageSize: size, totalPages: 1, totalItems: data.length },
  }
}

export const fetchProducts = (page: number, signal?: AbortSignal) =>
  fetchPage<Product>('/api/products', page, LIST_PAGE_SIZE, signal)

export const fetchProduct = async (id: number, signal?: AbortSignal) =>
  (await apiRequest<Product>(`/api/products/${id}`, { signal })).data

export const createProduct = async (input: ProductInput) =>
  (await apiRequest<Product>('/api/products', { method: 'POST', body: input })).data

export const updateProduct = async (id: number, input: ProductInput) =>
  (await apiRequest<Product>(`/api/products/${id}`, { method: 'PUT', body: input })).data

export const deleteProduct = async (id: number) => {
  await apiRequest<void>(`/api/products/${id}`, { method: 'DELETE' })
}

export const fetchTeams = (productId: number, page: number, signal?: AbortSignal) =>
  fetchPage<Team>(`/api/products/${productId}/teams`, page, LIST_PAGE_SIZE, signal)

export const createTeam = async (productId: number, input: TeamInput) =>
  (await apiRequest<Team>(`/api/products/${productId}/teams`, { method: 'POST', body: input })).data

export const updateTeam = async (id: number, input: TeamInput) =>
  (await apiRequest<Team>(`/api/teams/${id}`, { method: 'PUT', body: input })).data

export const deleteTeam = async (id: number) => {
  await apiRequest<void>(`/api/teams/${id}`, { method: 'DELETE' })
}

/** All members of a team, so that nobody who is already in it can be offered again. */
export async function fetchTeamMembers(teamId: number, signal?: AbortSignal) {
  const members: TeamMember[] = []
  let page = 0
  let totalPages = 1
  while (page < totalPages) {
    const result = await fetchPage<TeamMember>(`/api/teams/${teamId}/members`, page, MAX_PAGE_SIZE, signal)
    members.push(...result.items)
    totalPages = result.metadata.totalPages
    page += 1
  }
  return members
}

export const addTeamMember = async (teamId: number, userId: number) =>
  (await apiRequest<TeamMember>(`/api/teams/${teamId}/members`, { method: 'POST', body: { userId } })).data

export const removeTeamMember = async (teamId: number, userId: number) => {
  await apiRequest<void>(`/api/teams/${teamId}/members?userId=${userId}`, { method: 'DELETE' })
}

/** The first page of the organization's members, which is all that the selects offer. */
export const fetchOrgMembers = (signal?: AbortSignal) =>
  fetchPage<OrgMember>('/api/members', 0, MAX_PAGE_SIZE, signal)
