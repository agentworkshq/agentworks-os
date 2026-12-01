import { toast } from 'sonner'
import { ApiException } from '@/lib/api'

/** Shows the message of the server, with its error code when there is one. */
export function toastError(error: Error, id?: string) {
  const errorCode = error instanceof ApiException ? error.errorCode : undefined
  toast.error(error.message, { id, description: errorCode ? `Error code: ${errorCode}` : undefined })
}
