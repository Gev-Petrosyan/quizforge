<script setup lang="ts">
import type { TopicMastery } from '@/api/types'
import DifficultyBadge from '@/components/ui/DifficultyBadge.vue'
import { DIFFICULTY_LABEL, mastery, pluralize, relativeTime } from '@/lib/format'

// Thresholds are required on purpose: they are tunable per learner, so a default would draw the wrong bands.
defineProps<{ topics: TopicMastery[]; easyThreshold: number; hardThreshold: number }>()
</script>

<template>
  <div>
    <ul class="space-y-1" role="list">
      <li
        v-for="item in topics"
        :key="item.topic.id"
        class="group relative grid grid-cols-[minmax(0,8.5rem)_minmax(0,1fr)_3rem] items-center gap-3 rounded-lg px-2 py-2 hover:bg-raised/60 focus-within:bg-raised/60 sm:grid-cols-[minmax(0,12.5rem)_minmax(0,1fr)_3rem_5.5rem]"
        tabindex="0"
        :aria-label="`${item.topic.name}: mastery ${mastery(item.mastery)}, ${DIFFICULTY_LABEL[item.currentDifficulty]} difficulty, ${item.practiced ? pluralize(item.attemptsCount, 'attempt') : 'not practiced yet'}`"
      >
        <span class="truncate text-sm text-ink">{{ item.topic.name }}</span>
        <span class="relative h-2 rounded-full bg-line-soft" aria-hidden="true">
          <span
            class="absolute inset-y-0 left-0 rounded-full transition-[width] duration-500"
            :class="item.practiced ? 'bg-accent' : 'bg-[repeating-linear-gradient(135deg,var(--color-line)_0_3px,transparent_3px_6px)]'"
            :style="{ width: `${item.mastery * 100}%` }"
          />
          <span class="absolute -inset-y-1 w-px bg-ink-subtle/50" :style="{ left: `${easyThreshold * 100}%` }" />
          <span class="absolute -inset-y-1 w-px bg-ink-subtle/50" :style="{ left: `${hardThreshold * 100}%` }" />
        </span>
        <span class="text-right font-mono text-[13px] tabular-nums" :class="item.practiced ? 'text-ink' : 'text-ink-subtle'">
          {{ mastery(item.mastery) }}
        </span>
        <span class="hidden justify-end sm:flex"><DifficultyBadge :difficulty="item.currentDifficulty" /></span>

        <!-- Hover / focus detail. -->
        <span
          class="pointer-events-none absolute bottom-full left-1/2 z-10 mb-1 hidden w-56 -translate-x-1/2 rounded-lg bg-overlay px-3 py-2 text-xs shadow-[var(--shadow-pop)] group-hover:block group-focus:block"
          aria-hidden="true"
        >
          <span class="block font-medium text-ink">{{ item.topic.name }}</span>
          <span class="mt-0.5 block text-ink-muted">
            Mastery <span class="font-mono text-ink">{{ mastery(item.mastery) }}</span> ·
            {{ DIFFICULTY_LABEL[item.currentDifficulty] }} next
          </span>
          <span class="block text-ink-muted">
            {{ item.practiced ? `${pluralize(item.attemptsCount, 'attempt')} · ${relativeTime(item.lastAttemptAt)}` : 'Not practiced yet' }}
          </span>
        </span>
      </li>
    </ul>
    <div class="mt-4 flex flex-wrap items-center gap-x-5 gap-y-2 px-2 text-xs text-ink-subtle">
      <span class="inline-flex items-center gap-2"><span class="h-2 w-5 rounded-full bg-accent" />Practiced</span>
      <span class="inline-flex items-center gap-2">
        <span class="h-2 w-5 rounded-full bg-[repeating-linear-gradient(135deg,var(--color-line)_0_3px,transparent_3px_6px)] ring-1 ring-line" />
        Not practiced (starting value)
      </span>
      <span class="inline-flex items-center gap-2"><span class="h-3 w-px bg-ink-subtle" />Band thresholds {{ easyThreshold.toFixed(2) }} / {{ hardThreshold.toFixed(2) }}</span>
    </div>
  </div>
</template>
