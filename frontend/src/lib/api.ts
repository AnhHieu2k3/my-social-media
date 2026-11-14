import type { AuthResponse } from './types'

/**
 * Fetch wrapper for the gateway API. The access token lives only in memory; the refresh token
 * is an httpOnly cookie the browser sends to /api/auth/refresh. On a 401 we refresh once and retry.
 */

let accessToken: string | null = null
let refreshing: Promise<AuthResponse | null> | null = null
let onSignedOut: () => void = () => {}

export function getAccessToken() {
  return accessToken
}

export function setAccessToken(token: string | null) {
  accessToken = token
}

export function onAuthLost(handler: () => void) {
  onSignedOut = handler
}

export class ApiError extends Error {
  constructor(
    public status: number,
    message: string,
  ) {
    super(message)
  }
}

/** Gets a new access token using the refresh cookie. Concurrent callers share one request. */
export function refreshSession(): Promise<AuthResponse | null> {
  refreshing ??= fetch('/api/auth/refresh', { method: 'POST' })
    .then(async (res) => {
      if (!res.ok) {
        accessToken = null
        return null
      }
      const body = (await res.json()) as AuthResponse
      accessToken = body.accessToken
      return body
    })
    .finally(() => {
      refreshing = null
    })
  return refreshing
}

export async function api<T>(path: string, options: { method?: string; body?: unknown } = {}, retried = false): Promise<T> {
  const headers: Record<string, string> = {}
  if (options.body !== undefined) headers['Content-Type'] = 'application/json'
  if (accessToken) headers.Authorization = `Bearer ${accessToken}`

  const res = await fetch(`/api${path}`, {
    method: options.method ?? 'GET',
    headers,
    body: options.body !== undefined ? JSON.stringify(options.body) : undefined,
  })

  if (res.status === 401 && !retried && !path.startsWith('/auth/')) {
    if (await refreshSession()) return api<T>(path, options, true)
    onSignedOut()
  }
  if (!res.ok) {
    let message = res.statusText
    try {
      const problem = await res.json()
      message = problem.detail ?? problem.title ?? message
      // Validation errors list the failing fields
      if (problem.errors?.length) message = problem.errors.map((e: { field?: string; defaultMessage?: string }) => `${e.field ?? ''} ${e.defaultMessage ?? ''}`.trim()).join(', ')
    } catch {
      /* not JSON */
    }
    if (res.status === 429) message = 'Too many attempts, please wait a moment'
    throw new ApiError(res.status, message)
  }
  if (res.status === 204) return undefined as T
  return (await res.json()) as T
}
