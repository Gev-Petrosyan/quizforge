<script setup lang="ts">
import {
  ArrowDownRight,
  ArrowRight,
  ArrowUpRight,
  Calculator,
  Check,
  CircleCheck,
  CircleMinus,
  CircleX,
  ExternalLink,
  Lightbulb,
  Minus,
  RefreshCw,
} from '@lucide/vue'
import { computed, ref, watch } from 'vue'
import { useRouter } from 'vue-router'

import { api } from '@/api'
import type { ReviewOption, ReviewQuestion } from '@/api/types'
import AppBadge from '@/components/ui/AppBadge.vue'
import AppButton from '@/components/ui/AppButton.vue'
import AppCard from '@/components/ui/AppCard.vue'
import DifficultyBadge from '@/components/ui/DifficultyBadge.vue'
import ErrorState from '@/components/ui/ErrorState.vue'
import MasteryMeter from '@/components/ui/MasteryMeter.vue'
import PageHeader from '@/components/ui/PageHeader.vue'
import SegmentedControl from '@/components/ui/SegmentedControl.vue'
import SkeletonBlock from '@/components/ui/SkeletonBlock.vue'
import { useResource } from '@/composables/useResource'
import {
  DECISION_LABEL,
  DIFFICULTY_LABEL,
  PROVIDER_LABEL,
  dateTime,
  decimal,
  duration,
  mastery,
  percent,
  signedDelta,
} from '@/lib/format'

const props = defineProps<{ id: number }>()
const router = useRouter()
const OPTION_KEYS = ['A', 'B', 'C', 'D']

const { data: attempt, error, reload } = useResource(() => api.attempt(props.id))

watch(attempt, (value) => {
  if (value?.status === 'IN_PROGRESS') void router.replace({ name: 'player', params: { id: value.id } })
})

const result = computed(() => attempt.value?.result ?? null)
const change = computed(() => attempt.value?.adaptation ?? null)
const delta = computed(() => (change.value ? change.value.newMastery - change.value.previousMastery : 0))

const filter = ref<'all' | 'missed'>('all')
const missedCount = computed(() => attempt.value?.questions.filter((q) => !q.correct).length ?? 0)
const reviewQuestions = computed(() =>
  (attempt.value?.questions ?? []).filter((q) => filter.value === 'all' || !q.correct),
)
const filterOptions = computed(() => [
  { value: 'all' as const, label: `All (${attempt.value?.questions.length ?? 0})` },
  { value: 'missed' as const, label: `To review (${missedCount.value})` },
])

function outcome(question: ReviewQuestion) {
  if (question.selectedOptionId === null) return { label: 'Unanswered', icon: CircleMinus, tone: 'text-ink-subtle' }
  return question.correct
    ? { label: 'Correct', icon: CircleCheck, tone: 'text-accent' }
    : { label: 'Incorrect', icon: CircleX, tone: 'text-danger' }
}

function optionClass(question: ReviewQuestion, option: ReviewOption): string {
  if (option.correct) return 'border-accent-line bg-accent-soft'
  if (option.id === question.selectedOptionId) return 'border-danger-line bg-danger-soft'
  return 'border-line-soft bg-canvas/40'
}

const headline = computed(() => {
  const accuracy = result.value?.accuracy ?? 0
  if (accuracy === 1) return 'Perfect score'
  if (accuracy >= 0.8) return 'Strong result'
  if (accuracy >= 0.5) return 'Solid progress'
  return 'Keep practising'
})
</script>

<template>
  <ErrorState v-if="error && !attempt" :error="error" title="Could not load these results" @retry="reload" />

  <div v-else-if="!attempt || !result" class="space-y-6" aria-busy="true" aria-label="Loading results">
    <SkeletonBlock class="h-16 w-2/3" />
    <div class="grid gap-6 lg:grid-cols-[minmax(0,5fr)_minmax(0,7fr)]">
      <SkeletonBlock class="h-72" />
      <SkeletonBlock class="h-72" />
    </div>
    <SkeletonBlock class="h-96" />
  </div>

  <template v-else>
    <PageHeader
      eyebrow="Results"
      :title="`${attempt.topic.name}, ${DIFFICULTY_LABEL[attempt.difficulty].toLowerCase()}`"
      :description="`Submitted ${dateTime(attempt.submittedAt)} · ${PROVIDER_LABEL[attempt.provider]}`"
    >
      <template #actions>
        <AppButton :to="{ name: 'analytics-progress' }" variant="ghost">View analytics</AppButton>
        <AppButton
          variant="primary"
          :to="{ name: 'factory', query: { topicId: String(attempt.topic.id), difficulty: change?.newDifficulty ?? attempt.difficulty } }"
        >
          <RefreshCw class="size-4" aria-hidden="true" /> Practise again
        </AppButton>
      </template>
    </PageHeader>

    <div class="grid gap-6 lg:grid-cols-[minmax(0,5fr)_minmax(0,7fr)]">
      <section class="card flex flex-col p-5 sm:p-6" aria-labelledby="score-title">
        <h2 id="score-title" class="text-[15px] font-semibold text-ink">{{ headline }}</h2>
        <div class="mt-5 flex items-end gap-3">
          <p class="font-mono text-6xl leading-none font-medium tracking-tight text-ink tabular-nums">
            {{ result.correctCount }}<span class="text-3xl text-ink-subtle">/{{ result.totalQuestions }}</span>
          </p>
          <p class="mb-1 font-mono text-xl text-accent tabular-nums">{{ percent(result.accuracy) }}</p>
        </div>
        <div
          class="mt-5 flex h-2 gap-[2px] overflow-hidden rounded-full"
          role="img"
          :aria-label="`${result.correctCount} correct, ${result.incorrectCount} incorrect, ${result.unansweredCount} unanswered`"
        >
          <span v-if="result.correctCount" class="bg-accent" :style="{ flex: result.correctCount }" />
          <span v-if="result.incorrectCount" class="bg-danger" :style="{ flex: result.incorrectCount }" />
          <span v-if="result.unansweredCount" class="bg-line" :style="{ flex: result.unansweredCount }" />
        </div>
        <dl class="mt-6 grid grid-cols-2 gap-x-4 gap-y-4 text-sm sm:grid-cols-3 lg:grid-cols-2 xl:grid-cols-3">
          <div>
            <dt class="flex items-center gap-1.5 text-ink-subtle"><span class="size-2 rounded-full bg-accent" />Correct</dt>
            <dd class="mt-0.5 font-mono text-lg text-ink tabular-nums">{{ result.correctCount }}</dd>
          </div>
          <div>
            <dt class="flex items-center gap-1.5 text-ink-subtle"><span class="size-2 rounded-full bg-danger" />Incorrect</dt>
            <dd class="mt-0.5 font-mono text-lg text-ink tabular-nums">{{ result.incorrectCount }}</dd>
          </div>
          <div>
            <dt class="flex items-center gap-1.5 text-ink-subtle"><span class="size-2 rounded-full bg-line" />Unanswered</dt>
            <dd class="mt-0.5 font-mono text-lg text-ink tabular-nums">{{ result.unansweredCount }}</dd>
          </div>
          <div>
            <dt class="text-ink-subtle">Longest streak</dt>
            <dd class="mt-0.5 font-mono text-lg text-ink tabular-nums">{{ result.longestStreak }}</dd>
          </div>
          <div>
            <dt class="text-ink-subtle">Time taken</dt>
            <dd class="mt-0.5 font-mono text-lg text-ink tabular-nums">{{ duration(attempt.durationSeconds) }}</dd>
          </div>
          <div>
            <dt class="text-ink-subtle">Attempt score</dt>
            <dd class="mt-0.5 font-mono text-lg text-ink tabular-nums">{{ decimal(result.attemptScore) }}</dd>
          </div>
        </dl>
      </section>

      <section v-if="change" class="card p-5 sm:p-6" aria-labelledby="adaptation-title">
        <div class="flex flex-wrap items-center justify-between gap-2">
          <h2 id="adaptation-title" class="text-[15px] font-semibold text-ink">How QuizForge adapted</h2>
          <AppBadge :tone="change.decision === 'INCREASED' ? 'accent' : change.decision === 'DECREASED' ? 'warning' : 'neutral'">
            {{ DECISION_LABEL[change.decision] }}
          </AppBadge>
        </div>

        <div class="mt-5 grid gap-5 sm:grid-cols-2">
          <div>
            <p class="text-[13px] text-ink-subtle">Topic mastery</p>
            <p class="mt-1 flex flex-wrap items-center gap-2 font-mono text-2xl text-ink tabular-nums">
              <span class="text-ink-muted">{{ mastery(change.previousMastery) }}</span>
              <ArrowRight class="size-4 text-ink-subtle" aria-label="to" />
              <span>{{ mastery(change.newMastery) }}</span>
              <span
                class="inline-flex items-center gap-0.5 rounded-md px-1.5 py-0.5 text-[13px]"
                :class="delta > 0 ? 'bg-accent-soft text-accent' : delta < 0 ? 'bg-danger-soft text-danger' : 'bg-raised text-ink-muted'"
              >
                <component :is="delta > 0 ? ArrowUpRight : delta < 0 ? ArrowDownRight : Minus" class="size-3.5" aria-hidden="true" />
                {{ signedDelta(delta) }}
              </span>
            </p>
            <MasteryMeter
              class="mt-3"
              :value="change.newMastery"
              :easy-threshold="change.parameters.easyUpperThreshold"
              :hard-threshold="change.parameters.hardLowerThreshold"
              label="New topic mastery"
            />
          </div>
          <div>
            <p class="text-[13px] text-ink-subtle">Next quiz difficulty</p>
            <p class="mt-2 flex flex-wrap items-center gap-2">
              <DifficultyBadge :difficulty="change.previousDifficulty" />
              <ArrowRight class="size-4 text-ink-subtle" aria-label="to" />
              <DifficultyBadge :difficulty="change.newDifficulty" />
            </p>
          </div>
        </div>

        <p class="mt-5 rounded-xl border border-line-soft bg-canvas/50 p-4 text-sm leading-relaxed text-ink-muted">
          {{ change.reason }}
        </p>

        <details class="group mt-4">
          <summary class="flex cursor-pointer list-none items-center gap-2 text-sm font-medium text-ink-muted hover:text-ink">
            <Calculator class="size-4" aria-hidden="true" />
            Calculation and parameters used
            <ArrowRight class="size-3.5 transition-transform group-open:rotate-90" aria-hidden="true" />
          </summary>
          <dl class="mt-3 grid grid-cols-2 gap-x-6 gap-y-2 font-mono text-[13px] sm:grid-cols-3">
            <div><dt class="font-sans text-ink-subtle">Accuracy</dt><dd class="text-ink">{{ decimal(change.accuracy) }}</dd></div>
            <div><dt class="font-sans text-ink-subtle">Streak score</dt><dd class="text-ink">{{ decimal(change.streakScore) }}</dd></div>
            <template v-if="change.performanceScore !== null && change.quizDifficulty && change.difficultyCredit !== null">
              <div><dt class="font-sans text-ink-subtle">Performance</dt><dd class="text-ink">{{ decimal(change.performanceScore) }}</dd></div>
              <div>
                <dt class="font-sans text-ink-subtle">{{ DIFFICULTY_LABEL[change.quizDifficulty] }} quiz credit</dt>
                <dd class="text-ink">× {{ decimal(change.difficultyCredit) }}</dd>
              </div>
            </template>
            <div><dt class="font-sans text-ink-subtle">Attempt score</dt><dd class="text-ink">{{ decimal(change.attemptScore) }}</dd></div>
            <div><dt class="font-sans text-ink-subtle">Weights (prev / latest)</dt><dd class="text-ink">{{ decimal(change.parameters.previousMasteryWeight) }} / {{ decimal(change.parameters.latestAttemptWeight) }}</dd></div>
            <div><dt class="font-sans text-ink-subtle">Weights (acc / streak)</dt><dd class="text-ink">{{ decimal(change.parameters.accuracyWeight) }} / {{ decimal(change.parameters.streakWeight) }}</dd></div>
            <div><dt class="font-sans text-ink-subtle">Bands (easy / hard)</dt><dd class="text-ink">{{ decimal(change.parameters.easyUpperThreshold) }} / {{ decimal(change.parameters.hardLowerThreshold) }}</dd></div>
          </dl>
        </details>
      </section>
    </div>

    <section class="mt-6 card flex flex-col gap-4 p-5 sm:flex-row sm:items-center sm:justify-between sm:p-6" aria-label="Next step">
      <div>
        <p class="eyebrow text-accent">Next step</p>
        <p class="mt-1 text-ink">
          Your next {{ attempt.topic.name }} quiz will be
          <span class="font-semibold">{{ DIFFICULTY_LABEL[change?.newDifficulty ?? attempt.difficulty].toLowerCase() }}</span>.
        </p>
      </div>
      <div class="flex flex-wrap gap-2">
        <AppButton :to="{ name: 'dashboard' }">Choose another topic</AppButton>
        <AppButton
          variant="primary"
          :to="{ name: 'factory', query: { topicId: String(attempt.topic.id), difficulty: change?.newDifficulty ?? attempt.difficulty } }"
        >
          Continue with {{ attempt.topic.name }} <ArrowRight class="size-4" aria-hidden="true" />
        </AppButton>
      </div>
    </section>

    <AppCard title="Question review" description="Correct answers and explanations" class="mt-6">
      <template #actions>
        <SegmentedControl v-model="filter" label="Filter questions" :options="filterOptions" class="w-56" />
      </template>
      <p v-if="!reviewQuestions.length" class="flex items-center gap-2 py-6 text-sm text-ink-muted">
        <Check class="size-4 text-accent" aria-hidden="true" /> Nothing to review: every answer was correct.
      </p>
      <ol class="space-y-4">
        <li v-for="question in reviewQuestions" :key="question.id" class="rounded-[var(--radius-card)] border border-line-soft bg-canvas/40 p-4 sm:p-5">
          <div class="flex items-start gap-3">
            <component :is="outcome(question).icon" class="mt-0.5 size-5 shrink-0" :class="outcome(question).tone" aria-hidden="true" />
            <div class="min-w-0 flex-1">
              <p class="text-xs text-ink-subtle">
                Question {{ question.position + 1 }} · <span :class="outcome(question).tone">{{ outcome(question).label }}</span>
              </p>
              <h3 class="mt-1 font-medium text-ink">{{ question.text }}</h3>
            </div>
          </div>
          <ul class="mt-4 space-y-2 sm:pl-8" role="list">
            <li
              v-for="(option, optionIndex) in question.options"
              :key="option.id"
              class="flex items-start gap-3 rounded-lg border px-3 py-2.5 text-sm"
              :class="optionClass(question, option)"
            >
              <span class="font-mono text-xs leading-5 text-ink-subtle">{{ OPTION_KEYS[optionIndex] }}</span>
              <span class="min-w-0 flex-1 text-ink">{{ option.text }}</span>
              <span class="flex shrink-0 flex-wrap justify-end gap-1">
                <AppBadge v-if="option.id === question.selectedOptionId" :tone="option.correct ? 'accent' : 'danger'">Your answer</AppBadge>
                <AppBadge v-if="option.correct && option.id !== question.selectedOptionId" tone="accent">Correct answer</AppBadge>
              </span>
            </li>
          </ul>
          <div v-if="question.explanation" class="mt-4 flex gap-3 rounded-lg bg-raised/60 p-3 text-sm sm:ml-8">
            <Lightbulb class="mt-0.5 size-4 shrink-0 text-warning" aria-hidden="true" />
            <div class="min-w-0">
              <p class="text-ink-muted">{{ question.explanation }}</p>
              <a
                v-if="question.sourceUrl"
                :href="question.sourceUrl"
                target="_blank"
                rel="noopener noreferrer"
                class="link mt-2 inline-flex items-center gap-1 text-[13px] break-all"
              >
                {{ question.sourceTitle ?? 'Source' }} <ExternalLink class="size-3 shrink-0" aria-hidden="true" />
                <span class="sr-only">(opens in a new tab)</span>
              </a>
              <p v-else-if="question.sourceTitle" class="mt-2 text-[13px] text-ink-subtle">Source: {{ question.sourceTitle }}</p>
            </div>
          </div>
        </li>
      </ol>
    </AppCard>
  </template>
</template>
