import { useState } from 'react'
import { FormDialog } from '@/components/FormDialog'
import { FormField } from '@/components/FormField'
import { toFormErrors } from '@/lib/formErrors'
import type { Product } from '../api'
import { useSaveProduct } from '../queries'

type ProductDialogProps = {
  /** Absent when a new product is created. */
  product?: Product
  onClose: () => void
}

const labels = { name: 'Name', description: 'Description' }

export function ProductDialog({ product, onClose }: ProductDialogProps) {
  const [name, setName] = useState(product?.name ?? '')
  const [description, setDescription] = useState(product?.description ?? '')
  const save = useSaveProduct(product?.id)
  const errors = toFormErrors(save.error, labels).fields

  return (
    <FormDialog
      title={product ? 'Edit product' : 'Create new product'}
      description="A product groups the teams that work on it."
      submitLabel={product ? 'Save changes' : 'Create product'}
      pending={save.isPending}
      onClose={onClose}
      onSubmit={() => save.mutate({ name, description }, { onSuccess: onClose })}
    >
      <FormField label="Product name" name="name" value={name} onValueChange={setName} error={errors.name} />
      <FormField
        multiline
        label="Description"
        name="description"
        hint="Optional"
        value={description}
        onValueChange={setDescription}
        error={errors.description}
      />
    </FormDialog>
  )
}
