<script setup lang="ts">
export type BadgeTone = 'neutral' | 'accent' | 'danger' | 'warning' | 'info'

withDefaults(defineProps<{ tone?: BadgeTone }>(), { tone: 'neutral' })

const TONES: Record<BadgeTone, string> = {
  neutral: 'bg-raised text-ink-muted border-line',
  accent: 'bg-accent-soft text-accent border-accent-line',
  danger: 'bg-danger-soft text-danger border-danger-line',
  warning: 'bg-warning-soft text-warning border-[rgb(242_187_85/0.35)]',
  info: 'bg-info-soft text-info border-[rgb(127_168_245/0.35)]',
}
</script>

<template>
  <span
    class="inline-flex h-6 items-center gap-1 rounded-full border px-2 text-xs font-medium whitespace-nowrap"
    :class="TONES[tone]"
  >
    <slot />
  </span>
</template>
