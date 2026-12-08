<script setup lang="ts">
import { computed } from 'vue'

import { mastery as formatMastery } from '@/lib/format'

const props = withDefaults(
  defineProps<{ value: number; easyThreshold?: number; hardThreshold?: number; muted?: boolean; label: string }>(),
  { easyThreshold: 0.4, hardThreshold: 0.75, muted: false },
)

const width = computed(() => `${Math.max(0, Math.min(1, props.value)) * 100}%`)
</script>

<template>
  <div
    role="meter"
    :aria-label="label"
    aria-valuemin="0"
    aria-valuemax="1"
    :aria-valuenow="value"
    :aria-valuetext="formatMastery(value)"
    class="relative h-2 w-full rounded-full bg-line-soft"
  >
    <div
      class="absolute inset-y-0 left-0 rounded-full transition-[width] duration-500"
      :class="muted ? 'bg-line' : 'bg-accent'"
      :style="{ width }"
    />
    <!-- Ticks mark where the EASY and HARD bands begin. -->
    <span class="absolute -inset-y-0.5 w-px bg-ink-subtle/60" :style="{ left: `${easyThreshold * 100}%` }" aria-hidden="true" />
    <span class="absolute -inset-y-0.5 w-px bg-ink-subtle/60" :style="{ left: `${hardThreshold * 100}%` }" aria-hidden="true" />
  </div>
</template>
