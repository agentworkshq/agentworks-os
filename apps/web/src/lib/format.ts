const dateFormat = new Intl.DateTimeFormat('en', { day: 'numeric', month: 'short', year: 'numeric' })

/** An ISO-8601 instant as a date in the viewer's time zone. */
export function formatDate(instant: string) {
  return dateFormat.format(new Date(instant))
}
