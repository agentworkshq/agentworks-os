import { Navigate, Outlet } from 'react-router'
import { LoadingScreen } from '@/components/LoadingScreen'
import { useCurrentUser } from '../auth'

/** Pages for signed-out visitors. A logged-in user is sent to the dashboard. */
export function PublicOnlyRoute() {
  const { data, isFetched } = useCurrentUser()

  if (data) return <Navigate to="/dashboard" replace />

  // Only the first check blocks the page: a later one must not clear a half-filled form.
  return <div className="theme-public">{isFetched ? <Outlet /> : <LoadingScreen />}</div>
}
