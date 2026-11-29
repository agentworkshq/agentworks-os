import { ConfirmDialog } from '@/components/ConfirmDialog'
import type { Product } from '../api'
import { useDeleteProduct } from '../queries'

type DeleteProductDialogProps = {
  product: Product
  onDeleted?: () => void
  onClose: () => void
}

/** Asks before deleting. It closes after a refusal too, whose reason is shown as a notification. */
export function DeleteProductDialog({ product, onDeleted, onClose }: DeleteProductDialogProps) {
  const remove = useDeleteProduct()

  return (
    <ConfirmDialog
      open
      onOpenChange={(open) => !open && onClose()}
      title="Delete product?"
      description={`"${product.name}" will be deleted.`}
      confirmLabel="Delete product"
      destructive
      pending={remove.isPending}
      onConfirm={() =>
        remove.mutate(product.id, {
          onSuccess: onDeleted,
          onSettled: onClose,
        })
      }
    />
  )
}
