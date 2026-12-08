import { notifyUnauthorized, sessionToken } from './session'

/** Problem code the backend sends when the bearer token is missing, revoked or expired. */
export const UNAUTHENTICATED = 'UNAUTHENTICATED'

/** Error shape shared by every failed request; built from the backend's RFC 9457 problem details. */
export class ApiError extends Error {
  constructor(
    readonly status: number,
    readonly code: string,
    message: string,
    readonly violations: string[] = [],
  ) {
    super(message)
    this.name = 'ApiError'
  }

  get isNetworkError(): boolean {
    return this.status === 0
  }
}

interface ProblemDetail {
  detail?: string
  title?: string
  code?: string
  violations?: string[]
}

const DEFAULT_TIMEOUT_MS = 20_000
/** AI generation may take a while; the backend enforces its own provider timeout below this. */
export const GENERATION_TIMEOUT_MS = 180_000

interface RequestOptions {
  method?: 'GET' | 'POST' | 'PUT'
  body?: unknown
  timeoutMs?: number
}

export async function request<T>(path: string, options: RequestOptions = {}): Promise<T> {
  const controller = new AbortController()
  const timer = setTimeout(() => controller.abort(), options.timeoutMs ?? DEFAULT_TIMEOUT_MS)
  let response: Response
  try {
    const token = sessionToken()
    response = await fetch(`/api${path}`, {
      method: options.method ?? 'GET',
      headers: {
        Accept: 'application/json',
        ...(options.body === undefined ? {} : { 'Content-Type': 'application/json' }),
        ...(token ? { Authorization: `Bearer ${token}` } : {}),
      },
      body: options.body === undefined ? undefined : JSON.stringify(options.body),
      signal: controller.signal,
    })
  } catch (cause) {
    const timedOut = cause instanceof DOMException && cause.name === 'AbortError'
    throw new ApiError(
      0,
      timedOut ? 'TIMEOUT' : 'NETWORK_ERROR',
      timedOut
        ? 'The server took too long to respond. Please try again.'
        : 'Cannot reach the QuizForge server. Check that the backend is running.',
    )
  } finally {
    clearTimeout(timer)
  }

  if (!response.ok) {
    const error = await errorFromResponse(response)
    // Wrong credentials on the sign-in form are a 401 too, but with their own code; only a rejected
    // session ends the sign-in.
    if (error.code === UNAUTHENTICATED) notifyUnauthorized()
    throw error
  }
  if (response.status === 204) {
    return undefined as T
  }
  return (await response.json()) as T
}

async function errorFromResponse(response: Response): Promise<ApiError> {
  let problem: ProblemDetail = {}
  try {
    problem = (await response.json()) as ProblemDetail
  } catch {
    // Not JSON (for example a proxy error page); fall back to a generic message below.
  }
  const message =
    problem.detail ??
    (response.status >= 500
      ? 'Something went wrong on the server. Please try again.'
      : 'The request could not be completed.')
  return new ApiError(response.status, problem.code ?? `HTTP_${response.status}`, message, problem.violations ?? [])
}

export function toApiError(error: unknown): ApiError {
  if (error instanceof ApiError) return error
  return new ApiError(0, 'CLIENT_ERROR', 'Something went wrong in the browser. Please reload the page.')
}
