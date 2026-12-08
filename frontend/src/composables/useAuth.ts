import { computed } from 'vue'

import { api } from '@/api'
import { clearSession, saveSession, session } from '@/api/session'
import type { AuthResponse, LoginRequest, RegisterRequest } from '@/api/types'
import { useProfile } from './useProfile'

/** Prefix of the player's per-attempt answer drafts in sessionStorage (see QuizPlayerView). */
const ANSWER_DRAFT_PREFIX = 'quizforge.attempt.'

/** Sign-in state shared by the router guard, the shell and the sign-in pages. */
export function useAuth() {
  const { set: setProfile } = useProfile()
  const isAuthenticated = computed(() => session.value !== null)

  function start(response: AuthResponse): void {
    saveSession(response.token, response.expiresAt)
    setProfile(response.profile)
  }

  async function login(request: LoginRequest): Promise<void> {
    start(await api.login(request))
  }

  async function register(request: RegisterRequest): Promise<void> {
    start(await api.register(request))
  }

  /** Revokes the token on the server when possible; the local session ends either way. */
  async function logout(): Promise<void> {
    try {
      await api.logout()
    } catch {
      // Offline or already expired: forgetting the token locally is what matters.
    }
    forget()
  }

  /** Drops everything the previous learner left in this browser tab. */
  function forget(): void {
    clearSession()
    setProfile(null)
    clearAnswerDrafts()
  }

  return { isAuthenticated, login, register, logout, forget }
}

function clearAnswerDrafts(): void {
  try {
    for (const key of Object.keys(sessionStorage)) {
      if (key.startsWith(ANSWER_DRAFT_PREFIX)) sessionStorage.removeItem(key)
    }
  } catch {
    // Storage unavailable: there are no drafts to clear.
  }
}
