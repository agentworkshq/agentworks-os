import type { RouteObject } from 'react-router'
import { lazyPage } from '@/lib/lazyPage'

export const projectRoutes: RouteObject[] = [
  { path: '/products', element: lazyPage(() => import('./pages/ProductsPage'), 'ProductsPage'), handle: { title: 'Products' } },
  { path: '/products/:id', element: lazyPage(() => import('./pages/ProductDetailPage'), 'ProductDetailPage'), handle: { title: 'Products' } },
]
