<script setup lang="ts">
import { CloudOff, RotateCw, TriangleAlert } from '@lucide/vue'

import type { ApiError } from '@/api/client'
import AppButton from './AppButton.vue'

withDefaults(defineProps<{ error: ApiError; title?: string; compact?: boolean }>(), {
  title: 'Something went wrong',
  compact: false,
})
const emit = defineEmits<{ retry: [] }>()
</script>

<template>
  <div
    role="alert"
    class="flex gap-3 rounded-[var(--radius-card)] border border-danger-line bg-danger-soft text-left"
    :class="compact ? 'p-3' : 'p-4 sm:p-5'"
  >
    <component
      :is="error.isNetworkError ? CloudOff : TriangleAlert"
      class="mt-0.5 size-5 shrink-0 text-danger"
      aria-hidden="true"
    />
    <div class="min-w-0 flex-1">
      <p class="font-medium text-ink">{{ title }}</p>
      <p class="mt-0.5 text-sm text-ink-muted">{{ error.message }}</p>
      <ul v-if="error.violations.length" class="mt-2 list-disc space-y-0.5 pl-5 text-sm text-ink-muted">
        <li v-for="violation in error.violations" :key="violation">{{ violation }}</li>
      </ul>
    </div>
    <AppButton v-if="!compact" size="sm" variant="secondary" class="shrink-0 self-start" @click="emit('retry')">
      <RotateCw class="size-3.5" aria-hidden="true" />
      Retry
    </AppButton>
  </div>
</template>
