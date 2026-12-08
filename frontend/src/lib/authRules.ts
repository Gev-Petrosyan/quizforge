/**
 * Client mirror of the registration rules in the backend's AuthDtos. The server stays the authority; these only
 * give instant feedback. Keep the limits in sync with AuthDtos when either side changes.
 */
export const USERNAME_PATTERN = /^[A-Za-z0-9._-]{3,30}$/
export const MIN_PASSWORD_LENGTH = 8
/** BCrypt only reads 72 bytes, so the server rejects longer passwords instead of silently truncating them. */
export const MAX_PASSWORD_BYTES = 72
export const MAX_DISPLAY_NAME_LENGTH = 80

export interface RegistrationForm {
  username: string
  password: string
  confirmPassword: string
  displayName: string
}

export type RegistrationErrors = Partial<Record<keyof RegistrationForm, string>>

export function validateRegistration(form: RegistrationForm): RegistrationErrors {
  const errors: RegistrationErrors = {}

  const username = form.username.trim()
  if (!USERNAME_PATTERN.test(username)) {
    errors.username = 'Use 3–30 characters: letters, digits, dot, underscore or hyphen.'
  }

  const displayName = form.displayName.trim()
  if (!displayName) {
    errors.displayName = 'Enter the name to show in the app.'
  } else if (displayName.length > MAX_DISPLAY_NAME_LENGTH) {
    errors.displayName = `Use at most ${MAX_DISPLAY_NAME_LENGTH} characters.`
  }

  if (form.password.length < MIN_PASSWORD_LENGTH) {
    errors.password = `Use at least ${MIN_PASSWORD_LENGTH} characters.`
  } else if (new TextEncoder().encode(form.password).length > MAX_PASSWORD_BYTES) {
    errors.password = 'This password is too long. Use a shorter one.'
  }

  if (form.confirmPassword !== form.password) {
    errors.confirmPassword = 'The passwords do not match.'
  }

  return errors
}
