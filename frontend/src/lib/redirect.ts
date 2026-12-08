/**
 * Where to go after signing in. Only same-app paths are accepted, so a crafted `?redirect=` link cannot send
 * the learner to another site after they enter their password.
 */
export function safeRedirect(value: unknown, fallback = '/'): string {
  if (typeof value !== 'string') return fallback
  if (!value.startsWith('/') || value.startsWith('//') || value.startsWith('/\\')) return fallback
  if (value.startsWith('/login') || value.startsWith('/register')) return fallback
  return value
}
