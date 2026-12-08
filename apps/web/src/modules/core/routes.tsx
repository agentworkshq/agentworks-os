import { Navigate, type RouteObject } from 'react-router'
import { CoreLayout } from './CoreLayout'
import { AcceptInvitePage } from './pages/AcceptInvitePage'
import { ActivityPage } from './pages/ActivityPage'
import { DashboardPage } from './pages/DashboardPage'
import { ForgotPasswordPage } from './pages/ForgotPasswordPage'
import { LoginPage } from './pages/LoginPage'
import { MembersPage } from './pages/MembersPage'
import { ResetPasswordPage } from './pages/ResetPasswordPage'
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
      { path: '/forgot-password', element: <ForgotPasswordPage /> },
    ],
  },
  // Open to everyone: the page itself decides what a visitor can do with the link.
  { path: '/invite/accept', element: <AcceptInvitePage /> },
  // Also open to someone logged in, who may follow the link from their mail.
  { path: '/reset-password', element: <ResetPasswordPage /> },
  {
    element: <ProtectedRoute />,
    children: [
      {
        element: <CoreLayout />,
        children: [
          { path: '/dashboard', element: <DashboardPage />, handle: { title: 'Dashboard' } },
          { path: '/members', element: <MembersPage />, handle: { title: 'Members' } },
          { path: '/activity', element: <ActivityPage />, handle: { title: 'Activity' } },
          ...workspacePages,
        ],
      },
    ],
  },
  { path: '*', element: <Navigate to="/dashboard" replace /> },
]
