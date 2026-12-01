import { MutationCache, QueryCache, QueryClient } from '@tanstack/react-query'
import { ApiException } from '@/lib/api'
import { toastError } from '@/lib/notify'
import { currentUserKey } from './auth'

/**
 * A refused request can mean that the session ended, the role changed, or the user was deactivated or
 * removed (error code E029), so the current user is read again. Without an organization the app then
 * shows the no-organization card.
 */
function recheckCurrentUser(error: Error) {
  if (error instanceof ApiException && (error.httpStatus === 401 || error.httpStatus === 403)) {
    void queryClient.invalidateQueries({ queryKey: currentUserKey })
  }
}

function handleQueryError(error: Error) {
  // The id keeps several refused requests from stacking the same message.
  if (error instanceof ApiException && error.httpStatus === 403) toastError(error, error.message)
  recheckCurrentUser(error)
}

export const queryClient: QueryClient = new QueryClient({
  queryCache: new QueryCache({ onError: handleQueryError }),
  mutationCache: new MutationCache({ onError: recheckCurrentUser }),
  defaultOptions: {
    queries: {
      // Asking again cannot change the answer to a request the API refused.
      retry: (failures, error) =>
        failures < 2 && !(error instanceof ApiException && error.httpStatus >= 400 && error.httpStatus < 500),
    },
  },
})
