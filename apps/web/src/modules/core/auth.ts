import { type QueryClient, useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useNavigate } from 'react-router'
import { ApiException } from '@/lib/api'
import {
  type CurrentUser,
  fetchCurrentUser,
  fetchPublicConfig,
  logIn,
  logOut,
  requestPasswordReset,
  resetPassword,
  signUp,
  type SignupInput,
} from './api'

export const currentUserKey = ['auth', 'me'] as const

/** The data is null when nobody is logged in. */
export function useCurrentUser() {
  return useQuery({
    queryKey: currentUserKey,
    queryFn: async ({ signal }): Promise<CurrentUser | null> => {
      try {
        return await fetchCurrentUser(signal)
      } catch (error) {
        if (error instanceof ApiException && error.httpStatus === 401) return null
        throw error
      }
    },
    staleTime: 60_000,
    retry: false,
  })
}

/** Server settings, which do not change while the app is open. */
export function usePublicConfig() {
  return useQuery({
    queryKey: ['public', 'config'],
    queryFn: ({ signal }) => fetchPublicConfig(signal),
    staleTime: Infinity,
    gcTime: Infinity,
  })
}

async function storeCurrentUser(queryClient: QueryClient, user: CurrentUser | null) {
  // A request still in flight would otherwise overwrite the new state with the old one.
  await queryClient.cancelQueries({ queryKey: currentUserKey })
  queryClient.setQueryData(currentUserKey, user)
}

export function useLogin() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: logIn,
    onSuccess: (user) => storeCurrentUser(queryClient, user),
  })
}

/** Creates the account and logs the new user in. */
export function useSignup() {
  const queryClient = useQueryClient()
  const navigate = useNavigate()
  return useMutation({
    mutationFn: async (input: SignupInput) => {
      await signUp(input)
      try {
        return await logIn({ email: input.email, password: input.password })
      } catch {
        // The account exists now, so submitting the signup form again could only fail.
        return null
      }
    },
    onSuccess: async (user) => {
      if (user) {
        await storeCurrentUser(queryClient, user)
      } else {
        await navigate('/login', { replace: true })
      }
    },
  })
}

export function useForgotPassword() {
  return useMutation({ mutationFn: requestPasswordReset })
}

export function useResetPassword() {
  return useMutation({ mutationFn: resetPassword })
}

export function useLogout() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: async () => {
      try {
        await logOut()
      } catch (error) {
        // The session had already ended.
        if (!(error instanceof ApiException && error.httpStatus === 401)) throw error
      }
    },
    onSuccess: async () => {
      await storeCurrentUser(queryClient, null)
      // Nothing loaded for this user may be shown to the next one.
      queryClient.removeQueries({ predicate: (query) => query.queryKey[0] !== currentUserKey[0] && query.queryKey[0] !== 'public' })
    },
  })
}
