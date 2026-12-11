import type { ApiError, ApiResponse, Page, PageMetadata } from '@/lib/types'

const CSRF_COOKIE = 'XSRF-TOKEN'
const CSRF_HEADER = 'X-XSRF-TOKEN'

export class ApiException extends Error {
  /** 0 when no response was received. */
  readonly httpStatus: number
  readonly errorCode: string | undefined
  readonly errors: ApiError[]
  /** Seconds to wait before trying again, from the Retry-After header of a refusal. */
  readonly retryAfterSeconds: number | undefined

  constructor(
    httpStatus: number,
    errorCode: string | undefined,
    message: string,
    errors: ApiError[] = [],
    retryAfterSeconds?: number,
  ) {
    super(message)
    this.name = 'ApiException'
    this.httpStatus = httpStatus
    this.errorCode = errorCode
    this.errors = errors
    this.retryAfterSeconds = retryAfterSeconds
  }
}

export type ApiResult<T, M = PageMetadata> = {
  data: T
  metadata?: M
}

type ApiRequestOptions = {
  method?: 'GET' | 'POST' | 'PUT' | 'PATCH' | 'DELETE'
  body?: unknown
  signal?: AbortSignal
}

function readCookie(name: string): string | undefined {
  const prefix = `${name}=`
  const cookie = document.cookie.split('; ').find((entry) => entry.startsWith(prefix))
  return cookie && decodeURIComponent(cookie.slice(prefix.length))
}

/** The wait the server asks for, in whole seconds, when it sends one. */
function retryAfterOf(response: Response): number | undefined {
  const value = response.headers.get('Retry-After')
  return value && /^\d{1,6}$/.test(value.trim()) ? Number(value) : undefined
}

/** Calls the API. A 204 response has no data, so use `void` as the type for it. */
export async function apiRequest<T, M = PageMetadata>(
  path: string,
  { method = 'GET', body, signal }: ApiRequestOptions = {},
): Promise<ApiResult<T, M>> {
  const headers = new Headers({ Accept: 'application/json' })
  if (body !== undefined) headers.set('Content-Type', 'application/json')
  const csrfToken = readCookie(CSRF_COOKIE)
  if (csrfToken) headers.set(CSRF_HEADER, csrfToken)

  let response: Response
  try {
    response = await fetch(path, {
      method,
      headers,
      body: body === undefined ? undefined : JSON.stringify(body),
      credentials: 'include',
      signal,
    })
  } catch (error) {
    if (signal?.aborted) throw error
    throw new ApiException(0, undefined, 'The server could not be reached. Please try again.')
  }

  if (response.status === 204) return { data: undefined as T }

  const envelope = (await response.json().catch(() => null)) as ApiResponse<T, M> | null

  if (!response.ok) {
    throw new ApiException(
      response.status,
      envelope?.errorCode,
      envelope?.message ?? 'The request failed. Please try again.',
      envelope?.errors,
      retryAfterOf(response),
    )
  }
  if (!envelope) {
    throw new ApiException(response.status, undefined, 'The server sent an unreadable response.')
  }
  return { data: envelope.data, metadata: envelope.metadata }
}

/** Reads one page of a paginated list. Pages are counted from zero. */
export async function fetchPage<T>(path: string, page: number, size: number, signal?: AbortSignal): Promise<Page<T>> {
  const { data, metadata } = await apiRequest<T[]>(`${path}?page=${page}&size=${size}`, { signal })
  return {
    items: data,
    metadata: metadata ?? { currentPage: page, pageSize: size, totalPages: 1, totalItems: data.length },
  }
}
