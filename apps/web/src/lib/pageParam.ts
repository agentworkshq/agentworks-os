import { useEffect } from 'react'
import { useSearchParams } from 'react-router'
import type { PageMetadata } from '@/lib/types'

/**
 * The page of a list, kept in the `page` parameter. The address counts from one, the API from zero.
 * A page that no longer exists, for example after its last item went, is swapped for the last one.
 */
export function usePageParam() {
  const [searchParams, setSearchParams] = useSearchParams()
  const page = Math.max(0, (Math.trunc(Number(searchParams.get('page'))) || 1) - 1)

  function goToPage(next: number, replace = false) {
    setSearchParams(
      (current) => {
        const params = new URLSearchParams(current)
        if (next === 0) params.delete('page')
        else params.set('page', String(next + 1))
        return params
      },
      { replace },
    )
  }

  /** Call with the metadata of the loaded list. True while the page is past the end of it. */
  function useLastPageFallback(metadata: PageMetadata | undefined) {
    // Metadata of the previous page, shown while the next one loads, says nothing about this one.
    const isPastEnd = metadata?.currentPage === page && page > 0 && page >= metadata.totalPages
    const lastPage = Math.max(0, (metadata?.totalPages ?? 0) - 1)

    useEffect(() => {
      if (isPastEnd) goToPage(lastPage, true)
    }, [isPastEnd, lastPage])

    return isPastEnd
  }

  return { page, goToPage, useLastPageFallback }
}
