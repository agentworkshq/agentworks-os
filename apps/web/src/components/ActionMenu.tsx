import { Ellipsis, Pencil, Trash2 } from 'lucide-react'
import { useRef } from 'react'
import { Button } from '@/components/ui/button'
import {
  DropdownMenu,
  DropdownMenuContent,
  DropdownMenuItem,
  DropdownMenuTrigger,
} from '@/components/ui/dropdown-menu'

type ActionMenuProps = {
  /** Names the button, for example "Actions for Mobile App". */
  label: string
  /** An action that is left out is not offered. */
  onEdit?: () => void
  onDelete?: () => void
  className?: string
}

/** The menu of one item with its edit and delete actions. */
export function ActionMenu({ label, onEdit, onDelete, className }: ActionMenuProps) {
  const trigger = useRef<HTMLButtonElement>(null)
  if (!onEdit && !onDelete) return null
  // The focus goes back to the button before the action runs, so that a dialog it opens returns here.
  const choose = (action: () => void) => () => {
    trigger.current?.focus()
    action()
  }
  return (
    // Not modal, so that a dialog opened from here is the only thing holding the focus.
    <DropdownMenu modal={false}>
      <DropdownMenuTrigger asChild>
        <Button ref={trigger} variant="ghost" size="icon" aria-label={label} className={className}>
          <Ellipsis aria-hidden />
        </Button>
      </DropdownMenuTrigger>
      <DropdownMenuContent align="end" className="w-40">
        {onEdit && (
          <DropdownMenuItem onSelect={choose(onEdit)}>
            <Pencil aria-hidden />
            Edit
          </DropdownMenuItem>
        )}
        {onDelete && (
          <DropdownMenuItem variant="destructive" onSelect={choose(onDelete)}>
            <Trash2 aria-hidden />
            Delete
          </DropdownMenuItem>
        )}
      </DropdownMenuContent>
    </DropdownMenu>
  )
}
