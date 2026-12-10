import { keepPreviousData, type QueryKey, useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { toast } from 'sonner'
import { ApiException } from '@/lib/api'
import { toastError } from '@/lib/notify'
import { overviewKey } from '@/lib/queryKeys'
import * as api from './api'

const keys = {
  summary: [...overviewKey, 'summary'] as const,
  tree: [...overviewKey, 'tree'] as const,
  productLists: ['projects', 'products', 'list'] as const,
  productList: (page: number) => ['projects', 'products', 'list', page] as const,
  products: ['projects', 'products'] as const,
  product: (id: number) => ['projects', 'products', 'detail', id] as const,
  teams: (productId: number) => ['projects', 'teams', productId] as const,
  teamPage: (productId: number, page: number) => ['projects', 'teams', productId, page] as const,
  teamMembers: (teamId: number) => ['projects', 'teamMembers', teamId] as const,
  orgMembers: ['projects', 'orgMembers'] as const,
  teamOptions: ['projects', 'teamOptions'] as const,
  taskMembers: ['projects', 'taskMembers'] as const,
}

/** The member lists of this module, which change when someone is deactivated or removed. */
export const memberDirectoryKeys = [keys.orgMembers, keys.taskMembers, ['projects', 'teamMembers']] as const

export const isNotFound = (error: unknown) => error instanceof ApiException && error.httpStatus === 404

export function useDashboardSummary() {
  return useQuery({
    queryKey: keys.summary,
    queryFn: ({ signal }) => api.fetchDashboardSummary(signal),
  })
}

export function useProductTree() {
  return useQuery({
    queryKey: keys.tree,
    queryFn: ({ signal }) => api.fetchProductTree(signal),
  })
}

export function useProducts(page: number) {
  return useQuery({
    queryKey: keys.productList(page),
    queryFn: ({ signal }) => api.fetchProducts(page, signal),
    placeholderData: keepPreviousData,
  })
}

export function useProduct(id: number) {
  return useQuery({
    queryKey: keys.product(id),
    queryFn: ({ signal }) => api.fetchProduct(id, signal),
  })
}

export function useTeams(productId: number, page: number) {
  return useQuery({
    queryKey: keys.teamPage(productId, page),
    queryFn: ({ signal }) => api.fetchTeams(productId, page, signal),
    placeholderData: keepPreviousData,
  })
}

export function useTeamMembers(teamId: number) {
  return useQuery({
    queryKey: keys.teamMembers(teamId),
    queryFn: ({ signal }) => api.fetchTeamMembers(teamId, signal),
  })
}

export function useOrgMembers() {
  return useQuery({
    queryKey: keys.orgMembers,
    queryFn: ({ signal }) => api.fetchOrgMembers(signal),
  })
}

/** Every team of the organization, grouped by product. */
export function useTeamOptions() {
  return useQuery({
    queryKey: keys.teamOptions,
    queryFn: ({ signal }) => api.fetchTeamOptions(signal),
    staleTime: 5 * 60_000,
  })
}

type ChangeOptions<Input, Result> = {
  change: (input: Input) => Promise<Result>
  /** The cached data that is out of date afterwards. */
  stale: QueryKey[]
  success: string
  /** Set for forms, which show messages that belong to their fields themselves. */
  fields?: readonly string[]
}

/** A change on the server: reports the outcome and reloads what it affected. */
export function useChange<Input, Result>({ change, stale, success, fields = [] }: ChangeOptions<Input, Result>) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: change,
    onSuccess: () => {
      toast.success(success)
    },
    onError: (error) => {
      const errors = error instanceof ApiException ? error.errors : []
      const shownByForm = errors.length > 0 && errors.every(({ field }) => fields.includes(field))
      if (!shownByForm) toastError(error)
    },
    // After a failure too: it often means that the data on screen is out of date.
    onSettled: () => Promise.all(stale.map((queryKey) => queryClient.invalidateQueries({ queryKey }))),
  })
}

export function useSaveProduct(id: number | undefined) {
  return useChange({
    change: (input: api.ProductInput) =>
      id === undefined ? api.createProduct(input) : api.updateProduct(id, input),
    stale: [keys.products, keys.teamOptions, overviewKey],
    success: id === undefined ? 'Product created' : 'Product updated',
    fields: ['name', 'description'],
  })
}

export function useDeleteProduct() {
  return useChange({
    change: api.deleteProduct,
    // The deleted product itself is not reloaded: its page is being left.
    stale: [keys.productLists, keys.teamOptions, overviewKey],
    success: 'Product deleted',
  })
}

export function useSaveTeam(productId: number, id: number | undefined) {
  return useChange({
    change: (input: api.TeamInput) =>
      id === undefined ? api.createTeam(productId, input) : api.updateTeam(id, input),
    stale: [keys.teams(productId), keys.teamOptions, overviewKey],
    success: id === undefined ? 'Team created' : 'Team updated',
    fields: ['name', 'description'],
  })
}

export function useDeleteTeam(productId: number) {
  return useChange({
    change: api.deleteTeam,
    stale: [keys.teams(productId), keys.teamOptions, overviewKey],
    success: 'Team deleted',
  })
}

export function useAddTeamMember(teamId: number) {
  return useChange({
    change: (userId: number) => api.addTeamMember(teamId, userId),
    stale: [keys.teamMembers(teamId), keys.orgMembers],
    success: 'Member added',
  })
}

export function useRemoveTeamMember(teamId: number) {
  return useChange({
    change: (userId: number) => api.removeTeamMember(teamId, userId),
    stale: [keys.teamMembers(teamId)],
    success: 'Member removed',
  })
}
