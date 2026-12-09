import { type ComponentType, createElement, lazy, Suspense } from 'react'
import { RouteFallback } from '@/components/RouteFallback'

/** A route element whose page is loaded on first visit, with a spinner while it loads. */
export function lazyPage<K extends string>(load: () => Promise<Record<K, ComponentType>>, name: K) {
  const Page = lazy<ComponentType>(async () => ({ default: (await load())[name] }))
  return createElement(Suspense, { fallback: createElement(RouteFallback) }, createElement(Page))
}
