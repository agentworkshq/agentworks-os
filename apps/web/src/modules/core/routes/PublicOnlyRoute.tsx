import { Navigate, Outlet, useSearchParams } from 'react-router'
import { LoadingScreen } from '@/components/LoadingScreen'
import { useCurrentUser } from '../auth'
import { redirectTarget } from '../redirect'

/**
 * Pages for signed-out visitors. A logged-in user is sent on, to the page named by the `redirect`
 * parameter or else to the dashboard.
 */
export function PublicOnlyRoute() {
  const { data, isFetched } = useCurrentUser()
  const [searchParams] = useSearchParams()

  if (data) return <Navigate to={redirectTarget(searchParams.get('redirect'))} replace />

  // Only the first check blocks the page: a later one must not clear a half-filled form.
  return <div className="theme-public">{isFetched ? <Outlet /> : <LoadingScreen />}</div>
}
