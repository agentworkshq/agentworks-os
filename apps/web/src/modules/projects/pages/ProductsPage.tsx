import { Plus, Shapes } from 'lucide-react'
import { useEffect, useState } from 'react'
import { Link, useSearchParams } from 'react-router'
import { ActionMenu } from '@/components/ActionMenu'
import { type DataTableColumn, DataTable } from '@/components/DataTable'
import { EmptyState } from '@/components/EmptyState'
import { InitialsAvatar } from '@/components/InitialsAvatar'
import { LoadError } from '@/components/LoadError'
import { PageHeader } from '@/components/PageHeader'
import { Pagination } from '@/components/Pagination'
import { Button } from '@/components/ui/button'
import { formatDate } from '@/lib/format'
import type { Product } from '../api'
import { DeleteProductDialog } from '../components/DeleteProductDialog'
import { ProductDialog } from '../components/ProductDialog'
import { usePermissions } from '../permissions'
import { useProducts } from '../queries'

type OpenDialog = { kind: 'create' } | { kind: 'edit' | 'delete'; product: Product } | null

export function ProductsPage() {
  const [searchParams, setSearchParams] = useSearchParams()
  // The address counts pages from one, the API from zero.
  const page = Math.max(0, (Math.trunc(Number(searchParams.get('page'))) || 1) - 1)
  const [dialog, setDialog] = useState<OpenDialog>(null)
  const { canManageProjects } = usePermissions()
  const products = useProducts(page)

  const goToPage = (next: number) => setSearchParams(next === 0 ? {} : { page: String(next + 1) })

  // Deleting the last item of the last page leaves the page empty.
  const totalPages = products.data?.metadata.totalPages
  const isPastEnd = !products.isPlaceholderData && totalPages !== undefined && page > 0 && page >= totalPages

  useEffect(() => {
    if (isPastEnd) {
      setSearchParams(totalPages > 1 ? { page: String(totalPages) } : {}, { replace: true })
    }
  }, [isPastEnd, totalPages, setSearchParams])

  const columns: DataTableColumn<Product>[] = [
    {
      id: 'name',
      header: 'Name',
      className: 'min-w-40 whitespace-normal',
      cell: (product) => (
        <div className="flex items-center gap-3">
          <InitialsAvatar name={product.name} className="rounded-lg" />
          <Link
            to={`/products/${product.id}`}
            className="rounded-sm font-semibold wrap-anywhere text-foreground outline-none hover:text-link hover:underline focus-visible:ring-2 focus-visible:ring-ring"
          >
            {product.name}
          </Link>
        </div>
      ),
    },
    {
      id: 'description',
      header: 'Description',
      className: 'hidden w-full min-w-60 whitespace-normal md:table-cell',
      cell: (product) => (
        <p className="line-clamp-2 wrap-anywhere text-muted-foreground">{product.description ?? '—'}</p>
      ),
    },
    {
      id: 'created',
      header: 'Created',
      className: 'hidden sm:table-cell',
      cell: (product) => <time dateTime={product.createdOn}>{formatDate(product.createdOn)}</time>,
    },
  ]
  if (canManageProjects) {
    columns.push({
      id: 'actions',
      header: 'Actions',
      hideHeader: true,
      className: 'text-right',
      cell: (product) => (
        <ActionMenu
          label={`Actions for ${product.name}`}
          onEdit={() => setDialog({ kind: 'edit', product })}
          onDelete={() => setDialog({ kind: 'delete', product })}
        />
      ),
    })
  }

  const newProductButton = canManageProjects && (
    <Button size="lg" onClick={() => setDialog({ kind: 'create' })}>
      <Plus aria-hidden />
      New product
    </Button>
  )
  const isEmpty = products.data?.metadata.totalItems === 0

  let content
  if (products.isError) {
    content = (
      <LoadError title="Products could not be loaded" error={products.error} onRetry={() => void products.refetch()} />
    )
  } else if (isEmpty && !isPastEnd) {
    content = (
      <EmptyState
        icon={Shapes}
        title="No products yet"
        description={
          canManageProjects
            ? 'Create a product to organize the teams that work on it.'
            : 'Products appear here once an administrator creates them.'
        }
      >
        {newProductButton}
      </EmptyState>
    )
  } else {
    content = (
      <>
        <DataTable
          columns={columns}
          rows={products.data?.items ?? []}
          rowKey={(product) => product.id}
          loading={products.isPending || isPastEnd}
        />
        {products.data && <Pagination metadata={products.data.metadata} onPageChange={goToPage} />}
      </>
    )
  }

  return (
    <div className="space-y-page-md">
      <PageHeader
        title="Products"
        description="The products of your organization and the teams that work on them."
        actions={!isEmpty && newProductButton}
      />
      {content}

      {dialog?.kind === 'create' && <ProductDialog onClose={() => setDialog(null)} />}
      {dialog?.kind === 'edit' && <ProductDialog product={dialog.product} onClose={() => setDialog(null)} />}
      {dialog?.kind === 'delete' && (
        <DeleteProductDialog product={dialog.product} onClose={() => setDialog(null)} />
      )}
    </div>
  )
}
