<script setup lang="ts">
import { CircleAlert } from '@lucide/vue'

defineProps<{
  message: string
  details?: string[]
}>()
</script>

<template>
  <div
    role="alert"
    class="flex gap-2.5 rounded-[var(--radius-control)] border border-danger-line bg-danger-soft px-3 py-2.5 text-sm text-ink"
  >
    <CircleAlert class="mt-0.5 size-4 shrink-0 text-danger" aria-hidden="true" />
    <div class="min-w-0">
      <p>{{ message }}</p>
      <ul v-if="details?.length" class="mt-1 list-disc pl-4 text-ink-muted">
        <li v-for="detail in details" :key="detail">{{ detail }}</li>
      </ul>
    </div>
  </div>
</template>
