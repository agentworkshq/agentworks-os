import { Navigate, Outlet } from 'react-router'
import { LoadingScreen } from '@/components/LoadingScreen'
import { Button } from '@/components/ui/button'
import { useCurrentUser } from '../auth'

/** Renders its child routes only for a logged-in user. */
export function ProtectedRoute() {
  const { data, isPending, isFetching, refetch } = useCurrentUser()

  if (data === null) return <Navigate to="/login" replace />
  if (data) return <Outlet />
  if (isPending) return <LoadingScreen />

  return (
    <main className="flex min-h-svh flex-col items-center justify-center gap-4 p-page text-center">
      <p role="alert" className="text-body-md text-muted-foreground">
        Your account could not be loaded.
      </p>
      <Button variant="outline" disabled={isFetching} onClick={() => void refetch()}>
        Try again
      </Button>
    </main>
  )
}
