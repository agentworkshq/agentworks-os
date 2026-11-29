import { ApiException } from '@/lib/api'

type FormErrors<Field extends string> = {
  fields: Partial<Record<Field, string>>
  /** Set when the problem cannot be shown next to a field of the form. */
  general: string | undefined
}

/** Splits a failed submission into messages for the form's fields and one general message. */
export function toFormErrors<Field extends string>(
  error: Error | null,
  labels: Record<Field, string>,
): FormErrors<Field> {
  const fields: Partial<Record<Field, string>> = {}
  if (!error) return { fields, general: undefined }
  if (!(error instanceof ApiException)) {
    return { fields, general: 'Something went wrong. Please try again.' }
  }

  const unmatched: string[] = []
  for (const { field, message } of error.errors) {
    if (Object.hasOwn(labels, field)) {
      const name = field as Field
      const sentence = `${labels[name]} ${message}.`
      fields[name] = fields[name] ? `${fields[name]} ${sentence}` : sentence
    } else {
      unmatched.push(`${field} ${message}`)
    }
  }

  if (unmatched.length > 0) return { fields, general: unmatched.join(', ') }
  return { fields, general: Object.keys(fields).length > 0 ? undefined : error.message }
}
