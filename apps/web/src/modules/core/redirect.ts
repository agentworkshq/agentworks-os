const FALLBACK = '/dashboard'

/** The path to open after logging in. Anything that could lead away from this app is ignored. */
export function redirectTarget(requested: string | null) {
  if (!requested || !requested.startsWith('/') || requested.startsWith('//')) return FALLBACK
  // The address parser reads some characters, such as a backslash, as part of a host name.
  const { origin } = window.location
  return new URL(requested, origin).origin === origin ? requested : FALLBACK
}
