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
  cell: (row: Row) => ReactNode
}

type DataTableProps<Row> = {
  columns: DataTableColumn<Row>[]
  rows: Row[]
  rowKey: (row: Row) => string | number
  emptyMessage?: string
  loading?: boolean
}

export function DataTable<Row>({
  columns,
  rows,
  rowKey,
  emptyMessage = 'Nothing to show.',
  loading,
}: DataTableProps<Row>) {
  return (
    <div className="overflow-hidden rounded-lg border bg-card shadow-card">
      <Table aria-busy={loading}>
        <TableHeader>
          <TableRow>
            {columns.map((column) => (
              <TableHead key={column.id} className={cn('px-4 text-label-sm uppercase', column.className)}>
                <span className={cn(column.hideHeader && 'sr-only')}>{column.header}</span>
              </TableHead>
            ))}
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
              <TableRow key={rowKey(row)}>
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
