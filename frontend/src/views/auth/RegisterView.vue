<script setup lang="ts">
import { UserPlus } from '@lucide/vue'
import { computed, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'

import { toApiError, type ApiError } from '@/api/client'
import AuthLayout from '@/components/layout/AuthLayout.vue'
import AppButton from '@/components/ui/AppButton.vue'
import FormAlert from '@/components/ui/FormAlert.vue'
import PasswordInput from '@/components/ui/PasswordInput.vue'
import { useAuth } from '@/composables/useAuth'
import { MIN_PASSWORD_LENGTH, validateRegistration, type RegistrationForm } from '@/lib/authRules'
import { safeRedirect } from '@/lib/redirect'

const route = useRoute()
const router = useRouter()
const { register } = useAuth()

const form = reactive<RegistrationForm>({ username: '', displayName: '', password: '', confirmPassword: '' })
/** Field errors appear once the learner has tried to submit, not while they are still typing. */
const attempted = ref(false)
const submitting = ref(false)
const error = ref<ApiError | null>(null)

const errors = computed(() => (attempted.value ? validateRegistration(form) : {}))
const loginLink = computed(() => ({ name: 'login', query: route.query }))

async function submit() {
  if (submitting.value) return
  attempted.value = true
  error.value = null
  if (Object.keys(errors.value).length > 0) {
    focusFirstInvalid()
    return
  }
  submitting.value = true
  try {
    await register({
      username: form.username.trim(),
      displayName: form.displayName.trim(),
      password: form.password,
    })
    await router.replace(safeRedirect(route.query.redirect))
  } catch (cause) {
    error.value = toApiError(cause)
  } finally {
    submitting.value = false
  }
}

function focusFirstInvalid() {
  const order: (keyof RegistrationForm)[] = ['displayName', 'username', 'password', 'confirmPassword']
  const first = order.find((field) => errors.value[field])
  if (first) document.getElementById(`register-${first}`)?.focus()
}
</script>

<template>
  <AuthLayout title="Create your account" subtitle="Your quizzes, mastery and history stay with your account.">
    <form class="flex flex-col gap-4" novalidate @submit.prevent="submit">
      <FormAlert
        v-if="error"
        :message="error.code === 'USERNAME_TAKEN' ? 'That username is taken. Try another one.' : error.message"
        :details="error.violations"
      />

      <div>
        <label for="register-displayName" class="text-sm font-medium text-ink">Display name</label>
        <input
          id="register-displayName"
          v-model="form.displayName"
          type="text"
          class="field mt-2"
          autocomplete="name"
          maxlength="80"
          :aria-invalid="!!errors.displayName || undefined"
          :aria-describedby="errors.displayName ? 'register-displayName-error' : undefined"
          autofocus
        />
        <p v-if="errors.displayName" id="register-displayName-error" class="mt-1.5 text-xs text-danger">
          {{ errors.displayName }}
        </p>
      </div>

      <div>
        <label for="register-username" class="text-sm font-medium text-ink">Username</label>
        <input
          id="register-username"
          v-model="form.username"
          type="text"
          class="field mt-2"
          autocomplete="username"
          autocapitalize="off"
          spellcheck="false"
          maxlength="30"
          :aria-invalid="!!errors.username || undefined"
          aria-describedby="register-username-help"
        />
        <p
          id="register-username-help"
          class="mt-1.5 text-xs"
          :class="errors.username ? 'text-danger' : 'text-ink-subtle'"
        >
          {{ errors.username ?? 'Used to sign in. Not case-sensitive.' }}
        </p>
      </div>

      <div>
        <label for="register-password" class="text-sm font-medium text-ink">Password</label>
        <PasswordInput
          id="register-password"
          v-model="form.password"
          class="mt-2"
          autocomplete="new-password"
          :invalid="!!errors.password"
          describedby="register-password-help"
        />
        <p
          id="register-password-help"
          class="mt-1.5 text-xs"
          :class="errors.password ? 'text-danger' : 'text-ink-subtle'"
        >
          {{ errors.password ?? `At least ${MIN_PASSWORD_LENGTH} characters.` }}
        </p>
      </div>

      <div>
        <label for="register-confirmPassword" class="text-sm font-medium text-ink">Confirm password</label>
        <PasswordInput
          id="register-confirmPassword"
          v-model="form.confirmPassword"
          class="mt-2"
          autocomplete="new-password"
          :invalid="!!errors.confirmPassword"
          :describedby="errors.confirmPassword ? 'register-confirmPassword-error' : undefined"
        />
        <p v-if="errors.confirmPassword" id="register-confirmPassword-error" class="mt-1.5 text-xs text-danger">
          {{ errors.confirmPassword }}
        </p>
      </div>

      <AppButton type="submit" variant="primary" size="lg" block :loading="submitting">
        <UserPlus v-if="!submitting" class="size-4" aria-hidden="true" />
        Create account
      </AppButton>
    </form>

    <template #footer>
      Already have an account?
      <RouterLink :to="loginLink" class="link font-medium">Sign in</RouterLink>
    </template>
  </AuthLayout>
</template>
