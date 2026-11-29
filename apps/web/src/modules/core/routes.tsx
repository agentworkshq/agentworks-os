import { Navigate, type RouteObject } from 'react-router'
import { CoreLayout } from './CoreLayout'
import { DashboardPage } from './pages/DashboardPage'
import { LoginPage } from './pages/LoginPage'
import { SignupPage } from './pages/SignupPage'
import { ProtectedRoute } from './routes/ProtectedRoute'
import { PublicOnlyRoute } from './routes/PublicOnlyRoute'

/** The routes of the app. Pages of other modules are shown inside the workspace layout. */
export const coreRoutes = (workspacePages: RouteObject[]): RouteObject[] => [
  {
    element: <PublicOnlyRoute />,
    children: [
      { path: '/login', element: <LoginPage /> },
      { path: '/signup', element: <SignupPage /> },
    ],
  },
  {
    element: <ProtectedRoute />,
    children: [
      {
        element: <CoreLayout />,
        children: [
          { path: '/dashboard', element: <DashboardPage />, handle: { title: 'Dashboard' } },
          ...workspacePages,
        ],
      },
    ],
  },
  { path: '*', element: <Navigate to="/dashboard" replace /> },
]
