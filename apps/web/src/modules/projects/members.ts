import type { OrgMember, Page } from './api'

export const FORMER_MEMBER = 'Former member'

export const roleLabels = {
  ADMIN: 'Admin',
  LEAD: 'Lead',
  MEMBER: 'Member',
} as const

/** The name of a user, given the first page of the organization's members. */
export function memberName(userId: number, members: Page<OrgMember>) {
  const member = members.items.find((candidate) => candidate.id === userId)
  if (member) return member.name
  // With more pages than the one loaded, a missing person may well still be a member.
  return members.metadata.totalPages > 1 ? 'Unknown member' : FORMER_MEMBER
}
