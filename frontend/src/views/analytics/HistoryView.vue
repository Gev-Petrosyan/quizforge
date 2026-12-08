<script setup lang="ts">
import { ArrowRight, History, ListRestart, RotateCcw, SlidersHorizontal, Sparkles } from '@lucide/vue'
import { computed, ref, watch } from 'vue'

import { api } from '@/api'
import type { AdaptationEventType, AttemptStatus } from '@/api/types'
import AppBadge from '@/components/ui/AppBadge.vue'
import AppCard from '@/components/ui/AppCard.vue'
import DifficultyBadge from '@/components/ui/DifficultyBadge.vue'
import EmptyState from '@/components/ui/EmptyState.vue'
import ErrorState from '@/components/ui/ErrorState.vue'
import PaginationBar from '@/components/ui/PaginationBar.vue'
import SegmentedControl from '@/components/ui/SegmentedControl.vue'
import SkeletonBlock from '@/components/ui/SkeletonBlock.vue'
import { useResource } from '@/composables/useResource'
import { DECISION_LABEL, DIFFICULTY_LABEL, dateTime, decimal, duration, mastery, percent } from '@/lib/format'

const PAGE_SIZE = 10

// Attempts
const statusFilter = ref<'ALL' | AttemptStatus>('ALL')
const attemptPage = ref(0)
const attempts = useResource(() =>
  api.attempts({
    status: statusFilter.value === 'ALL' ? undefined : statusFilter.value,
    page: attemptPage.value,
    size: PAGE_SIZE,
  }),
)
watch(statusFilter, () => {
  attemptPage.value = 0
  void attempts.reload()
})
watch(attemptPage, () => void attempts.reload())
const STATUS_OPTIONS = [
  { value: 'ALL' as const, label: 'All' },
  { value: 'COMPLETED' as const, label: 'Completed' },
  { value: 'IN_PROGRESS' as const, label: 'In progress' },
]

// Adaptation events
const topics = useResource(() => api.topics())
const eventTopic = ref<number | ''>('')
const currentEpochOnly = ref(false)
const eventPage = ref(0)
const events = useResource(() =>
  api.adaptationEvents({
    topicId: eventTopic.value === '' ? undefined : eventTopic.value,
    currentEpochOnly: currentEpochOnly.value,
    page: eventPage.value,
    size: PAGE_SIZE,
  }),
)
watch([eventTopic, currentEpochOnly], () => {
  eventPage.value = 0
  void events.reload()
})
watch(eventPage, () => void events.reload())

const EVENT_META: Record<AdaptationEventType, { label: string; icon: typeof Sparkles; tone: 'accent' | 'info' | 'warning' }> = {
  ATTEMPT_COMPLETED: { label: 'Quiz completed', icon: Sparkles, tone: 'accent' },
  SETTINGS_UPDATED: { label: 'Parameters changed', icon: SlidersHorizontal, tone: 'info' },
  RESET: { label: 'Adaptation reset', icon: ListRestart, tone: 'warning' },
}

const attemptRows = computed(() => attempts.data.value?.content ?? [])
</script>

<template>
  <div class="space-y-6">
    <AppCard title="Quiz attempts" description="Every attempt is kept, including those before a reset." :padded="false" class="overflow-hidden">
      <template #actions>
        <SegmentedControl v-model="statusFilter" label="Filter by status" :options="STATUS_OPTIONS" class="w-72 max-w-full" />
      </template>
      <ErrorState v-if="attempts.error.value" :error="attempts.error.value" class="mx-5 mb-5" title="Could not load attempts" @retry="attempts.reload" />
      <div v-else-if="attempts.loading.value && !attempts.data.value" class="space-y-2 px-5 pb-5"><SkeletonBlock v-for="n in 5" :key="n" class="h-11" /></div>
      <EmptyState v-else-if="!attemptRows.length" :icon="History" title="No attempts here" description="Attempts matching this filter will be listed here." />
      <div v-else class="relative overflow-x-auto border-t border-line-soft" :class="attempts.loading.value ? 'opacity-60' : ''">
        <table class="w-full min-w-[720px] text-left text-sm">
          <thead class="text-xs text-ink-subtle">
            <tr class="border-b border-line-soft">
              <th scope="col" class="px-5 py-3 font-medium sm:px-6">Date</th>
              <th scope="col" class="px-3 py-3 font-medium">Topic</th>
              <th scope="col" class="px-3 py-3 font-medium">Difficulty</th>
              <th scope="col" class="px-3 py-3 text-right font-medium">Score</th>
              <th scope="col" class="px-3 py-3 text-right font-medium">Time</th>
              <th scope="col" class="px-5 py-3 text-right font-medium sm:px-6"><span class="sr-only">Action</span></th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="attempt in attemptRows" :key="attempt.id" class="border-b border-line-soft last:border-b-0 hover:bg-raised/40">
              <td class="px-5 py-3 whitespace-nowrap text-ink-muted sm:px-6">{{ dateTime(attempt.submittedAt ?? attempt.startedAt) }}</td>
              <td class="px-3 py-3 font-medium text-ink">{{ attempt.topic.name }}</td>
              <td class="px-3 py-3"><DifficultyBadge :difficulty="attempt.difficulty" /></td>
              <td class="px-3 py-3 text-right font-mono whitespace-nowrap text-ink tabular-nums">
                <template v-if="attempt.status === 'COMPLETED'">{{ attempt.correctCount }}/{{ attempt.totalQuestions }} · {{ percent(attempt.accuracy) }}</template>
                <AppBadge v-else tone="warning">In progress</AppBadge>
              </td>
              <td class="px-3 py-3 text-right text-ink-muted tabular-nums">{{ duration(attempt.durationSeconds) }}</td>
              <td class="px-5 py-3 text-right sm:px-6">
                <RouterLink
                  :to="{ name: attempt.status === 'COMPLETED' ? 'results' : 'player', params: { id: attempt.id } }"
                  class="link inline-flex items-center gap-1 text-[13px] font-medium whitespace-nowrap"
                >
                  {{ attempt.status === 'COMPLETED' ? 'Review' : 'Resume' }} <ArrowRight class="size-3.5" aria-hidden="true" />
                </RouterLink>
              </td>
            </tr>
          </tbody>
        </table>
      </div>
      <PaginationBar
        v-if="attempts.data.value"
        :page="attempts.data.value.page"
        :total-pages="attempts.data.value.totalPages"
        :total-elements="attempts.data.value.totalElements"
        :disabled="attempts.loading.value"
        @change="attemptPage = $event"
      />
    </AppCard>

    <AppCard title="Adaptation history" description="Why mastery and difficulty changed, with the parameters in effect at the time." :padded="false" class="overflow-hidden">
      <template #actions>
        <label for="event-topic" class="sr-only">Topic</label>
        <select id="event-topic" v-model="eventTopic" class="field h-8 w-40 py-0 text-[13px]">
          <option value="">All topics</option>
          <option v-for="topic in topics.data.value ?? []" :key="topic.id" :value="topic.id">{{ topic.name }}</option>
        </select>
        <label class="flex h-8 cursor-pointer items-center gap-2 text-[13px] whitespace-nowrap text-ink-muted">
          <input v-model="currentEpochOnly" type="checkbox" class="size-4 accent-[var(--color-accent)]" />
          Since last reset
        </label>
      </template>
      <ErrorState v-if="events.error.value" :error="events.error.value" class="mx-5 mb-5" title="Could not load the adaptation history" @retry="events.reload" />
      <div v-else-if="events.loading.value && !events.data.value" class="space-y-2 px-5 pb-5"><SkeletonBlock v-for="n in 4" :key="n" class="h-20" /></div>
      <EmptyState
        v-else-if="!events.data.value?.content.length"
        :icon="RotateCcw"
        title="No adaptation events"
        description="Events are recorded when you complete a quiz, change parameters or reset."
      />
      <ol v-else class="border-t border-line-soft" :class="events.loading.value ? 'opacity-60' : ''">
        <li v-for="event in events.data.value.content" :key="event.id" class="flex gap-4 border-b border-line-soft px-5 py-4 last:border-b-0 sm:px-6">
          <span class="mt-0.5 grid size-8 shrink-0 place-items-center rounded-lg border border-line bg-raised text-ink-muted">
            <component :is="EVENT_META[event.type].icon" class="size-4" aria-hidden="true" />
          </span>
          <div class="min-w-0 flex-1">
            <div class="flex flex-wrap items-center gap-x-2 gap-y-1">
              <AppBadge :tone="EVENT_META[event.type].tone">{{ EVENT_META[event.type].label }}</AppBadge>
              <span v-if="event.topic" class="text-sm font-medium text-ink">{{ event.topic.name }}</span>
              <span class="text-xs text-ink-subtle">{{ dateTime(event.createdAt) }} · epoch {{ event.epoch }}</span>
            </div>
            <div v-if="event.type === 'ATTEMPT_COMPLETED'" class="mt-2 flex flex-wrap items-center gap-x-4 gap-y-2 text-[13px]">
              <span class="font-mono text-ink tabular-nums">
                {{ mastery(event.previousMastery) }} → {{ mastery(event.newMastery) }}
              </span>
              <span v-if="event.previousDifficulty && event.newDifficulty" class="flex items-center gap-1.5">
                <DifficultyBadge :difficulty="event.previousDifficulty" />
                <ArrowRight class="size-3.5 text-ink-subtle" aria-label="to" />
                <DifficultyBadge :difficulty="event.newDifficulty" />
              </span>
              <span v-if="event.decision" class="text-ink-subtle">{{ DECISION_LABEL[event.decision] }}</span>
            </div>
            <p class="mt-2 text-[13px] leading-relaxed text-ink-muted">{{ event.reason }}</p>
            <details class="group mt-2">
              <summary class="cursor-pointer list-none text-xs font-medium text-ink-subtle hover:text-ink">
                Parameters in effect <ArrowRight class="inline size-3 transition-transform group-open:rotate-90" aria-hidden="true" />
              </summary>
              <p class="mt-1.5 font-mono text-xs leading-relaxed text-ink-muted">
                <template v-if="event.quizDifficulty && event.difficultyCredit !== null">
                  {{ DIFFICULTY_LABEL[event.quizDifficulty] }} quiz credit × {{ decimal(event.difficultyCredit) }} ·
                </template>
                weights {{ decimal(event.parameters.previousMasteryWeight) }}/{{ decimal(event.parameters.latestAttemptWeight) }} ·
                score {{ decimal(event.parameters.accuracyWeight) }}/{{ decimal(event.parameters.streakWeight) }} ·
                bands {{ decimal(event.parameters.easyUpperThreshold) }}–{{ decimal(event.parameters.hardLowerThreshold) }} ·
                margin {{ decimal(event.parameters.hysteresisMargin) }} · start {{ decimal(event.parameters.initialMastery) }}
              </p>
            </details>
          </div>
        </li>
      </ol>
      <PaginationBar
        v-if="events.data.value"
        :page="events.data.value.page"
        :total-pages="events.data.value.totalPages"
        :total-elements="events.data.value.totalElements"
        :disabled="events.loading.value"
        @change="eventPage = $event"
      />
    </AppCard>
  </div>
</template>
