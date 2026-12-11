import type { RouteObject } from 'react-router'
import { lazyPage } from '@/lib/lazyPage'

export const projectRoutes: RouteObject[] = [
  { path: '/products', element: lazyPage(() => import('./pages/ProductsPage'), 'ProductsPage'), handle: { title: 'Products' } },
  { path: '/products/:id', element: lazyPage(() => import('./pages/ProductDetailPage'), 'ProductDetailPage'), handle: { title: 'Products' } },
  { path: '/goals', element: lazyPage(() => import('./pages/MyGoalsPage'), 'MyGoalsPage'), handle: { title: 'My goals' } },
  { path: '/goals/:id', element: lazyPage(() => import('./pages/GoalDetailPage'), 'GoalDetailPage'), handle: { title: 'Products' } },
  { path: '/tasks/mine', element: lazyPage(() => import('./pages/MyTasksPage'), 'MyTasksPage'), handle: { title: 'My tasks' } },
]
