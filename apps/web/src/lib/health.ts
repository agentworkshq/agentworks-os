export type Health = {
  status: string
}

export async function fetchHealth(signal?: AbortSignal): Promise<Health> {
  const response = await fetch('/api/actuator/health', { signal })
  // An unhealthy API answers 503 with a status in the body, so the body is read before judging the response.
  const body = (await response.json().catch(() => null)) as Partial<Health> | null
  if (typeof body?.status !== 'string') {
    throw new Error(`Health check failed with HTTP ${response.status}`)
  }
  return { status: body.status }
}
