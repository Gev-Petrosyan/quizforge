<script setup lang="ts">
import { Activity, ArrowDownWideNarrow, Award, ChartLine, Layers } from '@lucide/vue'
import { computed, ref, watch } from 'vue'

import { api } from '@/api'
import type { AdaptationEvent } from '@/api/types'
import MasteryBars from '@/components/charts/MasteryBars.vue'
import TrendLineChart, { type TrendPoint } from '@/components/charts/TrendLineChart.vue'
import AppButton from '@/components/ui/AppButton.vue'
import AppCard from '@/components/ui/AppCard.vue'
import DifficultyBadge from '@/components/ui/DifficultyBadge.vue'
import EmptyState from '@/components/ui/EmptyState.vue'
import ErrorState from '@/components/ui/ErrorState.vue'
import SkeletonBlock from '@/components/ui/SkeletonBlock.vue'
import StatTile from '@/components/ui/StatTile.vue'
import { useResource } from '@/composables/useResource'
import {
  DECISION_LABEL,
  DIFFICULTY_LABEL,
  decimal,
  mastery,
  percent,
  relativeTime,
  shortDate,
} from '@/lib/format'

const TREND_ATTEMPTS = 40
const HISTORY_EVENTS = 100

const overview = useResource(async () => {
  const [topics, settings, attempts] = await Promise.all([
    api.topicMastery(),
    api.adaptationOverview(),
    api.attempts({ status: 'COMPLETED', size: TREND_ATTEMPTS }),
  ])
  return { topics, settings, attempts: [...attempts.content].reverse() }
})

const practiced = computed(() => overview.data.value?.topics.filter((t) => t.practiced) ?? [])
const strongest = computed(() => [...practiced.value].sort((a, b) => b.mastery - a.mastery)[0])
// Only meaningful once there is something to compare against.
const weakest = computed(() =>
  practiced.value.length > 1 ? [...practiced.value].sort((a, b) => a.mastery - b.mastery)[0] : undefined,
)
const thresholds = computed(() => overview.data.value?.settings.parameters)

const accuracyPoints = computed<TrendPoint[]>(() =>
  (overview.data.value?.attempts ?? []).map((attempt) => ({
    id: attempt.id,
    label: shortDate(attempt.submittedAt),
    value: attempt.accuracy ?? 0,
    details: [
      `${attempt.topic.name}, ${DIFFICULTY_LABEL[attempt.difficulty].toLowerCase()}`,
      `${attempt.correctCount}/${attempt.totalQuestions} correct`,
    ],
  })),
)

// Mastery history for one topic, read from the adaptation events of the current epoch.
const historyTopicId = ref<number | null>(null)
watch(practiced, (topics) => {
  if (historyTopicId.value === null || !topics.some((t) => t.topic.id === historyTopicId.value)) {
    historyTopicId.value = topics[0]?.topic.id ?? null
  }
})
const history = useResource<AdaptationEvent[]>(
  async () => {
    if (historyTopicId.value === null) return []
    const page = await api.adaptationEvents({ topicId: historyTopicId.value, currentEpochOnly: true, size: HISTORY_EVENTS })
    return page.content.filter((event) => event.type === 'ATTEMPT_COMPLETED').reverse()
  },
  { immediate: false },
)
watch(historyTopicId, () => void history.reload())

const masteryPoints = computed<TrendPoint[]>(() => {
  const events = history.data.value ?? []
  const first = events[0]
  if (!first) return []
  return [
    { id: 'start', label: 'Start', value: first.previousMastery ?? 0, details: [`Difficulty ${DIFFICULTY_LABEL[first.previousDifficulty ?? 'MEDIUM']}`] },
    ...events.map((event) => ({
      id: event.id,
      label: shortDate(event.createdAt),
      value: event.newMastery ?? 0,
      details: [
        `Accuracy ${percent(event.accuracy)} · score ${decimal(event.attemptScore ?? 0)}`,
        `${DECISION_LABEL[event.decision ?? 'UNCHANGED']}: ${DIFFICULTY_LABEL[event.newDifficulty ?? 'MEDIUM']}`,
      ],
    })),
  ]
})
const masteryReferences = computed(() =>
  thresholds.value
    ? [
        { value: thresholds.value.hardLowerThreshold, label: `HARD above ${decimal(thresholds.value.hardLowerThreshold)}` },
        { value: thresholds.value.easyUpperThreshold, label: `EASY below ${decimal(thresholds.value.easyUpperThreshold)}` },
      ]
    : [],
)
</script>

<template>
  <ErrorState v-if="overview.error.value && !overview.data.value" :error="overview.error.value" title="Could not load your progress" @retry="overview.reload" />

  <div v-else-if="!overview.data.value" class="space-y-6" aria-busy="true" aria-label="Loading progress">
    <div class="grid gap-4 sm:grid-cols-3"><SkeletonBlock v-for="n in 3" :key="n" class="h-[108px]" /></div>
    <SkeletonBlock class="h-72" />
    <div class="grid gap-6 lg:grid-cols-2"><SkeletonBlock class="h-72" /><SkeletonBlock class="h-72" /></div>
  </div>

  <div v-else class="space-y-6">
    <div class="grid grid-cols-2 gap-3 sm:grid-cols-3 sm:gap-4">
      <StatTile label="Topics practised" :value="`${practiced.length}/${overview.data.value.topics.length}`" :icon="Layers" :hint="`Adaptation epoch ${overview.data.value.settings.epoch}`" />
      <StatTile label="Strongest topic" :value="strongest ? mastery(strongest.mastery) : '—'" :icon="Award" :hint="strongest?.topic.name ?? 'No attempts yet'" />
      <StatTile class="col-span-2 sm:col-span-1" label="Needs most work" :value="weakest ? mastery(weakest.mastery) : '—'" :icon="ArrowDownWideNarrow" :hint="weakest?.topic.name ?? 'Practise two topics to compare'" />
    </div>

    <AppCard title="Mastery by topic" description="0 to 1 scale. Ticks mark the EASY and HARD band thresholds.">
      <MasteryBars
        :topics="overview.data.value.topics"
        :easy-threshold="overview.data.value.settings.parameters.easyUpperThreshold"
        :hard-threshold="overview.data.value.settings.parameters.hardLowerThreshold"
      />
    </AppCard>

    <div class="grid gap-6 lg:grid-cols-2">
      <AppCard title="Accuracy trend" :description="`Last ${accuracyPoints.length} completed quizzes, oldest first`">
        <TrendLineChart
          v-if="accuracyPoints.length"
          :points="accuracyPoints"
          value-label="Accuracy"
          label="Accuracy of each completed quiz over time"
          :height="230"
        />
        <EmptyState v-else :icon="ChartLine" title="No completed quizzes yet" description="Accuracy for each quiz appears here once you finish one.">
          <AppButton variant="primary" :to="{ name: 'factory' }">Create a quiz</AppButton>
        </EmptyState>
      </AppCard>

      <AppCard title="Mastery history" description="One topic, since the last reset. Dashed lines mark the difficulty bands.">
        <template v-if="practiced.length" #actions>
          <label for="history-topic" class="sr-only">Topic</label>
          <select id="history-topic" v-model="historyTopicId" class="field h-8 w-40 py-0 text-[13px]">
            <option v-for="item in practiced" :key="item.topic.id" :value="item.topic.id">{{ item.topic.name }}</option>
          </select>
        </template>
        <ErrorState v-if="history.error.value" :error="history.error.value" compact />
        <SkeletonBlock v-else-if="history.loading.value && !history.data.value" class="h-[230px]" />
        <TrendLineChart
          v-else-if="masteryPoints.length"
          :points="masteryPoints"
          value-label="Mastery"
          :format-value="mastery"
          :references="masteryReferences"
          label="Mastery after each attempt for the selected topic"
          :height="230"
        />
        <EmptyState v-else :icon="Activity" title="No mastery history yet" description="Complete a quiz to see how mastery moves after each attempt." />
      </AppCard>
    </div>

    <AppCard title="Topic details" :padded="false" class="overflow-hidden">
      <div class="relative overflow-x-auto border-t border-line-soft">
        <table class="w-full min-w-[640px] text-left text-sm">
          <thead class="text-xs text-ink-subtle">
            <tr class="border-b border-line-soft">
              <th scope="col" class="px-5 py-3 font-medium sm:px-6">Topic</th>
              <th scope="col" class="px-3 py-3 text-right font-medium">Mastery</th>
              <th scope="col" class="px-3 py-3 font-medium">Band</th>
              <th scope="col" class="px-3 py-3 font-medium">Next difficulty</th>
              <th scope="col" class="px-3 py-3 text-right font-medium">Attempts</th>
              <th scope="col" class="px-5 py-3 text-right font-medium sm:px-6">Last practised</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="item in overview.data.value.topics" :key="item.topic.id" class="border-b border-line-soft last:border-b-0">
              <th scope="row" class="px-5 py-3 font-medium text-ink sm:px-6">
                {{ item.topic.name }}
                <span class="block text-xs font-normal text-ink-subtle">{{ item.category }}</span>
              </th>
              <td class="px-3 py-3 text-right font-mono tabular-nums" :class="item.practiced ? 'text-ink' : 'text-ink-subtle'">{{ mastery(item.mastery) }}</td>
              <td class="px-3 py-3 text-ink-muted">{{ DIFFICULTY_LABEL[item.band] }}</td>
              <td class="px-3 py-3"><DifficultyBadge :difficulty="item.currentDifficulty" /></td>
              <td class="px-3 py-3 text-right font-mono text-ink-muted tabular-nums">{{ item.attemptsCount }}</td>
              <td class="px-5 py-3 text-right text-ink-muted sm:px-6">{{ item.practiced ? relativeTime(item.lastAttemptAt) : 'Not yet' }}</td>
            </tr>
          </tbody>
        </table>
      </div>
    </AppCard>
  </div>
</template>
