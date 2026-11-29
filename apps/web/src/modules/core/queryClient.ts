import { MutationCache, QueryCache, QueryClient } from '@tanstack/react-query'
import { ApiException } from '@/lib/api'
import { currentUserKey } from './auth'

/** A refused request can mean that the session ended or the role changed, so both are read again. */
function recheckCurrentUser(error: Error) {
  if (error instanceof ApiException && (error.httpStatus === 401 || error.httpStatus === 403)) {
    void queryClient.invalidateQueries({ queryKey: currentUserKey })
  }
}

export const queryClient: QueryClient = new QueryClient({
  queryCache: new QueryCache({ onError: recheckCurrentUser }),
  mutationCache: new MutationCache({ onError: recheckCurrentUser }),
  defaultOptions: {
    queries: {
      // Asking again cannot change the answer to a request the API refused.
      retry: (failures, error) =>
        failures < 2 && !(error instanceof ApiException && error.httpStatus >= 400 && error.httpStatus < 500),
    },
  },
})
