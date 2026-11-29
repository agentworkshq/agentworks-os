/** A problem with one field or parameter of a request. */
export type ApiError = {
  field: string
  message: string
}

export type PageMetadata = {
  /** Zero based. */
  currentPage: number
  pageSize: number
  totalPages: number
  totalItems: number
}

/** The envelope of every API response that has a body. */
export type ApiResponse<T> = {
  status: string
  message: string
  errorCode?: string
  data: T
  metadata?: PageMetadata
  errors?: ApiError[]
  path?: string
  /** ISO-8601 instant in UTC. */
  timestamp: string
}
