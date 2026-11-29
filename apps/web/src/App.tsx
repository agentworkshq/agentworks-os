import { createBrowserRouter, RouterProvider } from 'react-router'
import { coreRoutes } from '@/modules/core/routes'
import { projectRoutes } from '@/modules/projects/routes'
import { HomePage } from '@/pages/HomePage'

const router = createBrowserRouter([{ path: '/', element: <HomePage /> }, ...coreRoutes(projectRoutes)])

export function App() {
  return <RouterProvider router={router} />
}
