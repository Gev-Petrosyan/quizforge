import { readonly, ref } from 'vue'

/**
 * The signed-in session: a bearer token issued by /api/auth and its expiry. Kept in localStorage so a reload
 * or a new tab stays signed in; the server remains the authority and answers 401 once the token is revoked or
 * expired. Storage can be unavailable (private mode, blocked site data), so every access is guarded and the
 * app then simply keeps the session in memory for this tab.
 */
interface StoredSession {
  token: string
  expiresAt: string
}

const STORAGE_KEY = 'quizforge.session'

const current = ref<StoredSession | null>(readStored())

function readStored(): StoredSession | null {
  try {
    const raw = localStorage.getItem(STORAGE_KEY)
    if (!raw) return null
    const parsed = JSON.parse(raw) as Partial<StoredSession>
    if (typeof parsed.token !== 'string' || typeof parsed.expiresAt !== 'string') return null
    return isExpired(parsed.expiresAt) ? null : { token: parsed.token, expiresAt: parsed.expiresAt }
  } catch {
    return null
  }
}

function isExpired(expiresAt: string): boolean {
  const time = Date.parse(expiresAt)
  return Number.isNaN(time) || time <= Date.now()
}

export function sessionToken(): string | null {
  const session = current.value
  if (!session) return null
  if (isExpired(session.expiresAt)) {
    clearSession()
    return null
  }
  return session.token
}

export function saveSession(token: string, expiresAt: string): void {
  current.value = { token, expiresAt }
  try {
    localStorage.setItem(STORAGE_KEY, JSON.stringify(current.value))
  } catch {
    // Storage unavailable: the session lives in memory for this tab only.
  }
}

export function clearSession(): void {
  current.value = null
  try {
    localStorage.removeItem(STORAGE_KEY)
  } catch {
    // Nothing stored, nothing to remove.
  }
}

/** Reactive view for the router guard and the shell; use {@link sessionToken} to read the token itself. */
export const session = readonly(current)

/** Called when the server rejects the token (401 UNAUTHENTICATED); the app redirects to sign-in. */
let unauthorizedHandler: (() => void) | null = null

export function onUnauthorized(handler: () => void): void {
  unauthorizedHandler = handler
}

export function notifyUnauthorized(): void {
  clearSession()
  unauthorizedHandler?.()
}
