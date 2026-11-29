import { ChevronLeft, ChevronRight } from 'lucide-react'
import { Button } from '@/components/ui/button'
import type { PageMetadata } from '@/lib/types'

type PaginationProps = {
  metadata: PageMetadata
  /** Receives a zero-based page number. */
  onPageChange: (page: number) => void
}

export function Pagination({ metadata: { currentPage, totalPages }, onPageChange }: PaginationProps) {
  if (totalPages <= 1) return null

  return (
    <nav aria-label="Pagination" className="flex items-center justify-end gap-3">
      <span className="text-body-sm text-muted-foreground">
        Page {currentPage + 1} of {totalPages}
      </span>
      <Button
        variant="outline"
        size="icon"
        aria-label="Previous page"
        disabled={currentPage <= 0}
        onClick={() => onPageChange(currentPage - 1)}
      >
        <ChevronLeft aria-hidden />
      </Button>
      <Button
        variant="outline"
        size="icon"
        aria-label="Next page"
        disabled={currentPage >= totalPages - 1}
        onClick={() => onPageChange(currentPage + 1)}
      >
        <ChevronRight aria-hidden />
      </Button>
    </nav>
  )
}
