import { apiRequest, fetchPage } from '@/lib/api'
import type { Page } from '@/lib/types'
import { fetchMembers, type Role } from '@/modules/core/api'

export type { Page }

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

export type ProductInput = {
  name: string
  description: string
}

export type TeamInput = ProductInput & {
  leadUserId: number | null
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
export async function fetchOrgMembers(signal?: AbortSignal): Promise<Page<OrgMember>> {
  const { items, metadata } = await fetchMembers(0, MAX_PAGE_SIZE, signal)
  return { items: items.map(({ userId, name, email, role }) => ({ id: userId, name, email, role })), metadata }
}

export type DashboardSummary = {
  products: number
  teams: number
  activeMembers: number
  pendingInvites: number
  /** Tasks that are not done. */
  openTasks: number
  /** Open tasks whose due date has passed. */
  overdueTasks: number
  /** Open tasks assigned to the logged-in user. */
  myOpenTasks: number
}

export const fetchDashboardSummary = async (signal?: AbortSignal) =>
  (await apiRequest<DashboardSummary>('/api/dashboard/summary', { signal })).data

/** One product with its teams, as the dashboard shows it. */
export type ProductWithTeams = {
  product: Product
  teams: Team[]
}

export const DASHBOARD_PRODUCT_LIMIT = 10

/** The first products of the organization with their teams. */
export async function fetchProductTree(signal?: AbortSignal): Promise<Page<ProductWithTeams>> {
  const products = await fetchPage<Product>('/api/products', 0, DASHBOARD_PRODUCT_LIMIT, signal)
  const items = await Promise.all(
    products.items.map(async (product) => {
      const teams = await fetchPage<Team>(`/api/products/${product.id}/teams`, 0, MAX_PAGE_SIZE, signal)
      return { product, teams: teams.items }
    }),
  )
  return { items, metadata: products.metadata }
}

/** The teams of one product, for a select that offers every team of the organization. */
export type TeamOptionGroup = {
  productId: number
  productName: string
  teams: Team[]
}

/** The first page of products and of each product's teams. Products without teams are left out. */
export async function fetchTeamOptions(signal?: AbortSignal): Promise<TeamOptionGroup[]> {
  const products = await fetchPage<Product>('/api/products', 0, MAX_PAGE_SIZE, signal)
  const groups = await Promise.all(
    products.items.map(async (product) => {
      const teams = await fetchPage<Team>(`/api/products/${product.id}/teams`, 0, MAX_PAGE_SIZE, signal)
      return { productId: product.id, productName: product.name, teams: teams.items }
    }),
  )
  return groups.filter((group) => group.teams.length > 0)
}
