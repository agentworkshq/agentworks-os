import { InitialsAvatar } from '@/components/InitialsAvatar'

/** The initials of the signed-in person in the primary tint. */
export function UserAvatar({ name }: { name: string }) {
  return <InitialsAvatar name={name} className="size-8 ring-0" />
}
