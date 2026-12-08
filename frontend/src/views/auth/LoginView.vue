<script setup lang="ts">
import { LogIn } from '@lucide/vue'
import { computed, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'

import { toApiError, type ApiError } from '@/api/client'
import AuthLayout from '@/components/layout/AuthLayout.vue'
import AppButton from '@/components/ui/AppButton.vue'
import FormAlert from '@/components/ui/FormAlert.vue'
import PasswordInput from '@/components/ui/PasswordInput.vue'
import { useAuth } from '@/composables/useAuth'
import { safeRedirect } from '@/lib/redirect'

const route = useRoute()
const router = useRouter()
const { login } = useAuth()

const form = reactive({ username: '', password: '' })
const submitting = ref(false)
const error = ref<ApiError | null>(null)

const canSubmit = computed(() => form.username.trim() !== '' && form.password !== '')
const registerLink = computed(() => ({ name: 'register', query: route.query }))

async function submit() {
  if (!canSubmit.value || submitting.value) return
  submitting.value = true
  error.value = null
  try {
    await login({ username: form.username.trim(), password: form.password })
    await router.replace(safeRedirect(route.query.redirect))
  } catch (cause) {
    error.value = toApiError(cause)
    form.password = ''
  } finally {
    submitting.value = false
  }
}
</script>

<template>
  <AuthLayout title="Sign in" subtitle="Welcome back. Pick up where your mastery left off.">
    <form class="flex flex-col gap-4" novalidate @submit.prevent="submit">
      <FormAlert v-if="error" :message="error.message" />

      <div>
        <label for="login-username" class="text-sm font-medium text-ink">Username</label>
        <input
          id="login-username"
          v-model="form.username"
          type="text"
          class="field mt-2"
          autocomplete="username"
          autocapitalize="off"
          spellcheck="false"
          required
          autofocus
        />
      </div>

      <div>
        <label for="login-password" class="text-sm font-medium text-ink">Password</label>
        <PasswordInput id="login-password" v-model="form.password" class="mt-2" autocomplete="current-password" />
      </div>

      <AppButton type="submit" variant="primary" size="lg" block :loading="submitting" :disabled="!canSubmit">
        <LogIn v-if="!submitting" class="size-4" aria-hidden="true" />
        Sign in
      </AppButton>
    </form>

    <template #footer>
      New to QuizForge?
      <RouterLink :to="registerLink" class="link font-medium">Create an account</RouterLink>
    </template>
  </AuthLayout>
</template>
