import type { RouteObject } from 'react-router'
import { ProductDetailPage } from './pages/ProductDetailPage'
import { ProductsPage } from './pages/ProductsPage'

export const projectRoutes: RouteObject[] = [
  { path: '/products', element: <ProductsPage />, handle: { title: 'Products' } },
  { path: '/products/:id', element: <ProductDetailPage />, handle: { title: 'Products' } },
]
