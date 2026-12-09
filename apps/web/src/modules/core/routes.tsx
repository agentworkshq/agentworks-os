import { Navigate, type RouteObject } from 'react-router'
import { lazyPage } from '@/lib/lazyPage'
import { CoreLayout } from './CoreLayout'
import { ProtectedRoute } from './routes/ProtectedRoute'
import { PublicOnlyRoute } from './routes/PublicOnlyRoute'

/** The routes of the app. Pages of other modules are shown inside the workspace layout. */
export const coreRoutes = (workspacePages: RouteObject[]): RouteObject[] => [
  {
    element: <PublicOnlyRoute />,
    children: [
      { path: '/login', element: lazyPage(() => import('./pages/LoginPage'), 'LoginPage') },
      { path: '/signup', element: lazyPage(() => import('./pages/SignupPage'), 'SignupPage') },
      { path: '/forgot-password', element: lazyPage(() => import('./pages/ForgotPasswordPage'), 'ForgotPasswordPage') },
      { path: '/reset-password', element: lazyPage(() => import('./pages/ResetPasswordPage'), 'ResetPasswordPage') },
    ],
  },
  // Open to everyone: the page itself decides what a visitor can do with the link.
  { path: '/invite/accept', element: lazyPage(() => import('./pages/AcceptInvitePage'), 'AcceptInvitePage') },
  {
    element: <ProtectedRoute />,
    children: [
      {
        element: <CoreLayout />,
        children: [
          { path: '/dashboard', element: lazyPage(() => import('./pages/DashboardPage'), 'DashboardPage'), handle: { title: 'Dashboard' } },
          { path: '/members', element: lazyPage(() => import('./pages/MembersPage'), 'MembersPage'), handle: { title: 'Members' } },
          { path: '/activity', element: lazyPage(() => import('./pages/ActivityPage'), 'ActivityPage'), handle: { title: 'Activity' } },
          ...workspacePages,
        ],
      },
    ],
  },
  { path: '*', element: <Navigate to="/dashboard" replace /> },
]
