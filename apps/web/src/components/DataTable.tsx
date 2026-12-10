import { ArrowDown, ArrowUp, ArrowUpDown } from 'lucide-react'
import type { ReactNode } from 'react'
import { Skeleton } from '@/components/ui/skeleton'
import { Table, TableBody, TableCell, TableHead, TableHeader, TableRow } from '@/components/ui/table'
import { cn } from '@/lib/utils'

export type DataTableColumn<Row> = {
  id: string
  header: string
  /** Hides the header text visually, for a column of controls. */
  hideHeader?: boolean
  className?: string
  /** Makes the header a button that asks for the rows to be sorted by this key. */
  sortKey?: string
  cell: (row: Row) => ReactNode
}

export type TableSort = {
  key: string
  direction: 'asc' | 'desc'
}

type DataTableProps<Row> = {
  columns: DataTableColumn<Row>[]
  rows: Row[]
  rowKey: (row: Row) => string | number
  emptyMessage?: string
  loading?: boolean
  sort?: TableSort
  onSortChange?: (key: string) => void
  /** Makes the whole row clickable. Keep a link or button inside the row for the keyboard. */
  onRowClick?: (row: Row) => void
}

export function DataTable<Row>({
  columns,
  rows,
  rowKey,
  emptyMessage = 'Nothing to show.',
  loading,
  sort,
  onSortChange,
  onRowClick,
}: DataTableProps<Row>) {
  return (
    <div className="overflow-hidden rounded-lg border bg-card shadow-card">
      <Table aria-busy={loading}>
        <TableHeader>
          <TableRow>
            {columns.map((column) => {
              const direction = column.sortKey !== undefined && sort?.key === column.sortKey ? sort.direction : undefined
              const sorted = direction !== undefined
              const SortIcon = !sorted ? ArrowUpDown : direction === 'asc' ? ArrowUp : ArrowDown
              return (
                <TableHead
                  key={column.id}
                  className={cn('px-4 text-label-sm uppercase', column.className)}
                  aria-sort={
                    column.sortKey && onSortChange
                      ? direction === undefined
                        ? 'none'
                        : direction === 'asc'
                          ? 'ascending'
                          : 'descending'
                      : undefined
                  }
                >
                  {column.sortKey && onSortChange ? (
                    <button
                      type="button"
                      onClick={() => onSortChange(column.sortKey!)}
                      className="-mx-1 inline-flex items-center gap-1 rounded-sm px-1 uppercase outline-none hover:text-foreground focus-visible:ring-2 focus-visible:ring-ring"
                    >
                      {column.header}
                      <SortIcon aria-hidden className={cn('size-3.5', !sorted && 'text-subtle-foreground')} />
                    </button>
                  ) : (
                    <span className={cn(column.hideHeader && 'sr-only')}>{column.header}</span>
                  )}
                </TableHead>
              )
            })}
          </TableRow>
        </TableHeader>
        <TableBody>
          {loading ? (
            [0, 1, 2].map((placeholder) => (
              <TableRow key={placeholder}>
                {columns.map((column) => (
                  <TableCell key={column.id} className={cn('px-4 py-4', column.className)}>
                    <Skeleton className="h-5 w-full" />
                  </TableCell>
                ))}
              </TableRow>
            ))
          ) : rows.length === 0 ? (
            <TableRow>
              <TableCell colSpan={columns.length} className="h-24 text-center text-muted-foreground">
                {emptyMessage}
              </TableCell>
            </TableRow>
          ) : (
            rows.map((row) => (
              <TableRow
                key={rowKey(row)}
                className={cn(onRowClick && 'cursor-pointer')}
                onClick={onRowClick && (() => onRowClick(row))}
              >
                {columns.map((column) => (
                  <TableCell key={column.id} className={cn('px-4 py-3', column.className)}>
                    {column.cell(row)}
                  </TableCell>
                ))}
              </TableRow>
            ))
          )}
        </TableBody>
      </Table>
    </div>
  )
}
