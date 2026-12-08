<script setup lang="ts">
import { CircleAlert, CircleCheck, Info, X } from '@lucide/vue'

import { useToast, type ToastTone } from '@/composables/useToast'

const { toasts, dismiss } = useToast()

const ICONS = { success: CircleCheck, error: CircleAlert, info: Info }
const ICON_TONE: Record<ToastTone, string> = {
  success: 'text-accent',
  error: 'text-danger',
  info: 'text-info',
}
</script>

<template>
  <div
    class="pointer-events-none fixed inset-x-0 bottom-20 z-50 flex flex-col items-center gap-2 px-4 lg:bottom-6"
    aria-live="polite"
    aria-atomic="false"
  >
    <div
      v-for="toast in toasts"
      :key="toast.id"
      :role="toast.tone === 'error' ? 'alert' : 'status'"
      class="pointer-events-auto flex w-full max-w-md animate-rise-in items-start gap-3 rounded-xl bg-overlay px-4 py-3 text-sm text-ink shadow-[var(--shadow-pop)]"
    >
      <component :is="ICONS[toast.tone]" class="mt-0.5 size-4 shrink-0" :class="ICON_TONE[toast.tone]" aria-hidden="true" />
      <p class="min-w-0 flex-1">{{ toast.message }}</p>
      <button
        type="button"
        class="-m-1 rounded p-1 text-ink-subtle hover:text-ink"
        aria-label="Dismiss notification"
        @click="dismiss(toast.id)"
      >
        <X class="size-3.5" aria-hidden="true" />
      </button>
    </div>
  </div>
</template>
