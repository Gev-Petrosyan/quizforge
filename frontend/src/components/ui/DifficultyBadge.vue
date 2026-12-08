<script setup lang="ts">
import type { Difficulty } from '@/api/types'
import { DIFFICULTY_LABEL } from '@/lib/format'

defineProps<{ difficulty: Difficulty }>()

const DOT: Record<Difficulty, string> = {
  EASY: 'bg-easy',
  MEDIUM: 'bg-medium',
  HARD: 'bg-hard',
}
const BARS: Record<Difficulty, number> = { EASY: 1, MEDIUM: 2, HARD: 3 }
</script>

<template>
  <span
    class="inline-flex h-6 items-center gap-1.5 rounded-full border border-line bg-raised px-2 text-xs font-medium whitespace-nowrap text-ink"
  >
    <!-- Three bars of rising height encode the level without relying on colour. -->
    <span class="flex h-2.5 items-end gap-[2px]" aria-hidden="true">
      <span
        v-for="level in 3"
        :key="level"
        class="w-[3px] rounded-[1px]"
        :class="level <= BARS[difficulty] ? DOT[difficulty] : 'bg-line'"
        :style="{ height: `${4 + level * 2}px` }"
      />
    </span>
    {{ DIFFICULTY_LABEL[difficulty] }}
  </span>
</template>
