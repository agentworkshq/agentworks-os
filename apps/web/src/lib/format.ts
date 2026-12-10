const dateFormat = new Intl.DateTimeFormat('en', { day: 'numeric', month: 'short', year: 'numeric' })
const dateTimeFormat = new Intl.DateTimeFormat('en', {
  day: 'numeric',
  month: 'short',
  year: 'numeric',
  hour: 'numeric',
  minute: '2-digit',
})
const relativeFormat = new Intl.RelativeTimeFormat('en', { numeric: 'auto' })

const units: [Intl.RelativeTimeFormatUnit, number][] = [
  ['year', 365 * 24 * 3600],
  ['month', 30 * 24 * 3600],
  ['day', 24 * 3600],
  ['hour', 3600],
  ['minute', 60],
]

/** An ISO-8601 instant as a date in the viewer's time zone. */
export function formatDate(instant: string) {
  return dateFormat.format(new Date(instant))
}

/** An ISO-8601 instant as a date and time in the viewer's time zone. */
export function formatDateTime(instant: string) {
  return dateTimeFormat.format(new Date(instant))
}

/** An ISO-8601 instant as a time relative to now, for example "5 minutes ago". */
export function formatRelative(instant: string) {
  const seconds = Math.round((new Date(instant).getTime() - Date.now()) / 1000)
  const [unit, size] = units.find(([, size]) => Math.abs(seconds) >= size) ?? ['minute', 60]
  if (Math.abs(seconds) < 60) return 'Just now'
  return relativeFormat.format(Math.round(seconds / size), unit)
}

const dueDateFormat = new Intl.DateTimeFormat(undefined, { day: 'numeric', month: 'short', year: 'numeric' })

/** A calendar date such as 2025-05-10, shown in the viewer's format. It has no time zone, so none is applied. */
export function formatCalendarDate(date: string) {
  const [year, month, day] = date.split('-').map(Number)
  return dueDateFormat.format(new Date(year, month - 1, day))
}
