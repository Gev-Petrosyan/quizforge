import { shallowRef } from 'vue'

import { api } from '@/api'
import type { Profile, UpdateProfileRequest } from '@/api/types'

const profile = shallowRef<Profile | null>(null)
let pending: Promise<Profile> | null = null
/** Bumped on sign-in and sign-out, so a profile request from the previous session cannot land afterwards. */
let generation = 0

/** The signed-in learner's profile, loaded once and shared by every view. */
export function useProfile() {
  async function load(): Promise<Profile> {
    if (profile.value) return profile.value
    const startedIn = generation
    pending ??= api.profile().finally(() => {
      pending = null
    })
    const loaded = await pending
    if (startedIn === generation) profile.value = loaded
    return loaded
  }

  async function update(changes: Partial<UpdateProfileRequest>): Promise<Profile> {
    const current = await load()
    profile.value = await api.updateProfile({
      displayName: changes.displayName ?? current.displayName,
      preferredQuestionCount: changes.preferredQuestionCount ?? current.preferredQuestionCount,
      timerEnabled: changes.timerEnabled ?? current.timerEnabled,
    })
    return profile.value
  }

  /** Replaces the cached profile, e.g. with the one returned by sign-in; null forgets it on sign-out. */
  function set(next: Profile | null): void {
    generation++
    pending = null
    profile.value = next
  }

  return { profile, load, update, set }
}
