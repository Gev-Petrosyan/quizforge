<script setup lang="ts">
import {
  ArrowRight,
  CircleCheckBig,
  Clock3,
  Flame,
  Gauge,
  History,
  Layers,
  Plus,
  Sparkles,
  Target,
  TrendingUp,
} from '@lucide/vue'
import { computed } from 'vue'

import { api } from '@/api'
import type { AttemptSummary, Difficulty } from '@/api/types'
import MasteryBars from '@/components/charts/MasteryBars.vue'
import AppBadge from '@/components/ui/AppBadge.vue'
import AppButton from '@/components/ui/AppButton.vue'
import AppCard from '@/components/ui/AppCard.vue'
import DifficultyBadge from '@/components/ui/DifficultyBadge.vue'
import EmptyState from '@/components/ui/EmptyState.vue'
import ErrorState from '@/components/ui/ErrorState.vue'
import MasteryMeter from '@/components/ui/MasteryMeter.vue'
import PageHeader from '@/components/ui/PageHeader.vue'
import SkeletonBlock from '@/components/ui/SkeletonBlock.vue'
import StatTile from '@/components/ui/StatTile.vue'
import { useProfile } from '@/composables/useProfile'
import { useResource } from '@/composables/useResource'
import { duration, mastery, percent, pluralize, relativeTime } from '@/lib/format'

const { profile } = useProfile()
const { data, error, loading, reload } = useResource(() => api.dashboard())

const stats = computed(() => data.value?.statistics)
const title = computed(() => {
  if (!profile.value) return 'Dashboard'
  // Someone who has not finished a quiz yet (for example right after registering) is not coming "back".
  const greeting = stats.value?.completedQuizzes ? 'Welcome back' : 'Welcome'
  return `${greeting}, ${profile.value.displayName}`
})

function practiceLink(topicId: number, difficulty?: Difficulty) {
  return { name: 'factory', query: { topicId: String(topicId), ...(difficulty ? { difficulty } : {}) } }
}

function attemptLink(attempt: AttemptSummary) {
  return { name: attempt.status === 'COMPLETED' ? 'results' : 'player', params: { id: attempt.id } }
}
</script>

<template>
  <PageHeader :title="title" description="Your progress across every topic, and what to practise next.">
    <template #actions>
      <AppButton variant="primary" :to="{ name: 'factory' }">
        <Plus class="size-4" aria-hidden="true" />
        Create quiz
      </AppButton>
    </template>
  </PageHeader>

  <ErrorState v-if="error && !data" :error="error" title="Could not load your dashboard" @retry="reload" />

  <div v-else-if="loading && !data" class="space-y-6" aria-busy="true" aria-label="Loading dashboard">
    <div class="grid grid-cols-2 gap-3 lg:grid-cols-5 lg:gap-4">
      <SkeletonBlock v-for="n in 5" :key="n" class="h-[108px]" />
    </div>
    <div class="grid gap-6 lg:grid-cols-3">
      <SkeletonBlock class="h-56 lg:col-span-2" />
      <SkeletonBlock class="h-56" />
    </div>
    <SkeletonBlock class="h-72" />
  </div>

  <div v-else-if="data && stats" class="space-y-6">
    <section aria-label="Key statistics" class="grid grid-cols-2 gap-3 lg:grid-cols-5 lg:gap-4">
      <StatTile label="Quizzes completed" :value="String(stats.completedQuizzes)" :icon="CircleCheckBig" hint="All time" />
      <StatTile label="Accuracy" :value="percent(stats.averageAccuracy)" :icon="Target" hint="Correct answers across all quizzes" />
      <StatTile label="Overall mastery" :value="mastery(stats.overallMastery)" :icon="Gauge" hint="Mean of practised topics" />
      <StatTile
        label="Topics practised"
        :value="`${stats.topicsPracticed}/${stats.totalTopics}`"
        :icon="Layers"
        hint="Since the last reset"
      />
      <StatTile
        class="col-span-2 lg:col-span-1"
        label="Study time"
        :value="duration(stats.totalStudySeconds)"
        :icon="Clock3"
        hint="Time spent in quizzes"
      />
    </section>

    <div class="grid gap-6 lg:grid-cols-3">
      <section
        v-if="data.recommendation"
        aria-labelledby="recommendation-title"
        class="card relative overflow-hidden p-5 sm:p-6 lg:col-span-2"
      >
        <div
          class="pointer-events-none absolute -top-24 -right-24 size-64 rounded-full bg-accent/10 blur-3xl"
          aria-hidden="true"
        />
        <div class="relative flex h-full flex-col">
          <p class="eyebrow flex items-center gap-1.5 text-accent">
            <Sparkles class="size-3.5" aria-hidden="true" />
            Recommended next
          </p>
          <h2 id="recommendation-title" class="mt-3 text-xl font-semibold text-ink sm:text-2xl">
            {{ data.recommendation.topic.name }}
          </h2>
          <div class="mt-2 flex flex-wrap items-center gap-2">
            <DifficultyBadge :difficulty="data.recommendation.difficulty" />
            <AppBadge v-if="data.recommendation.mastery !== null">
              Mastery <span class="font-mono">{{ mastery(data.recommendation.mastery) }}</span>
            </AppBadge>
            <AppBadge v-else>Not practised yet</AppBadge>
          </div>
          <p class="mt-4 max-w-xl text-[15px] text-ink-muted">{{ data.recommendation.reason }}</p>
          <div class="mt-6 flex flex-wrap gap-2 sm:mt-auto sm:pt-6">
            <AppButton
              variant="primary"
              :to="practiceLink(data.recommendation.topic.id, data.recommendation.difficulty)"
            >
              Practise {{ data.recommendation.topic.name }}
              <ArrowRight class="size-4" aria-hidden="true" />
            </AppButton>
            <AppButton variant="ghost" :to="{ name: 'analytics-progress' }">See all topics</AppButton>
          </div>
        </div>
      </section>

      <AppCard title="Weak areas" :description="`Topics below your starting mastery, ${mastery(data.weakAreaThreshold)}`">
        <ul v-if="data.weakAreas.length" class="space-y-4" role="list">
          <li v-for="item in data.weakAreas" :key="item.topic.id">
            <div class="mb-2 flex items-center justify-between gap-3">
              <RouterLink :to="practiceLink(item.topic.id, item.currentDifficulty)" class="truncate text-sm font-medium text-ink hover:text-accent">
                {{ item.topic.name }}
              </RouterLink>
              <span class="font-mono text-[13px] text-ink-muted tabular-nums">{{ mastery(item.mastery) }}</span>
            </div>
            <MasteryMeter
              :value="item.mastery"
              :easy-threshold="data.bandThresholds.easyUpperThreshold"
              :hard-threshold="data.bandThresholds.hardLowerThreshold"
              :label="`${item.topic.name} mastery`"
            />
          </li>
        </ul>
        <EmptyState
          v-else
          :icon="Flame"
          title="No weak areas"
          :description="stats.topicsPracticed ? `Every practised topic is at ${mastery(data.weakAreaThreshold)} mastery or above.` : 'Weak topics appear here once you complete a few quizzes.'"
        />
      </AppCard>
    </div>

    <div class="grid gap-6 lg:grid-cols-3">
      <AppCard title="Mastery by topic" description="0 to 1 scale; ticks mark the EASY and HARD bands" class="lg:col-span-2">
        <template #actions>
          <AppButton size="sm" variant="ghost" :to="{ name: 'analytics-progress' }">
            Details <ArrowRight class="size-3.5" aria-hidden="true" />
          </AppButton>
        </template>
        <MasteryBars
          :topics="data.topicMastery"
          :easy-threshold="data.bandThresholds.easyUpperThreshold"
          :hard-threshold="data.bandThresholds.hardLowerThreshold"
        />
      </AppCard>

      <AppCard title="Popular topics" description="Most practised on this instance">
        <ul class="-mx-2 space-y-1" role="list">
          <li v-for="item in data.popularTopics" :key="item.topic.id">
            <RouterLink
              :to="practiceLink(item.topic.id)"
              class="group flex items-center gap-3 rounded-lg px-2 py-2.5 transition-colors hover:bg-raised"
            >
              <span class="grid size-9 shrink-0 place-items-center rounded-lg border border-line bg-raised text-ink-muted group-hover:text-accent">
                <TrendingUp class="size-4" aria-hidden="true" />
              </span>
              <span class="min-w-0 flex-1">
                <span class="block truncate text-sm font-medium text-ink">{{ item.topic.name }}</span>
                <span class="block truncate text-xs text-ink-subtle">
                  {{ item.topic.category }} · {{ pluralize(item.completedAttempts, 'completed quiz', 'completed quizzes') }}
                </span>
              </span>
              <ArrowRight class="size-4 shrink-0 text-ink-subtle transition-transform group-hover:translate-x-0.5 group-hover:text-ink" aria-hidden="true" />
            </RouterLink>
          </li>
        </ul>
      </AppCard>
    </div>

    <AppCard title="Recent attempts" :padded="false" class="overflow-hidden">
      <template #actions>
        <AppButton size="sm" variant="ghost" :to="{ name: 'analytics-history' }">
          Full history <ArrowRight class="size-3.5" aria-hidden="true" />
        </AppButton>
      </template>
      <div v-if="data.recentAttempts.length" class="border-t border-line-soft">
        <RouterLink
          v-for="attempt in data.recentAttempts"
          :key="attempt.id"
          :to="attemptLink(attempt)"
          class="grid grid-cols-[minmax(0,1fr)_auto] items-center gap-x-4 gap-y-1 border-b border-line-soft px-5 py-3.5 transition-colors last:border-b-0 hover:bg-raised/60 sm:grid-cols-[minmax(0,1fr)_6rem_7rem_6rem_7rem] sm:px-6"
        >
          <span class="min-w-0">
            <span class="block truncate text-sm font-medium text-ink">{{ attempt.topic.name }}</span>
            <span class="block text-xs text-ink-subtle sm:hidden">
              {{ attempt.status === 'COMPLETED' ? `${attempt.correctCount}/${attempt.totalQuestions} correct` : 'In progress' }}
              · {{ relativeTime(attempt.submittedAt ?? attempt.startedAt) }}
            </span>
          </span>
          <span class="justify-self-end sm:justify-self-start"><DifficultyBadge :difficulty="attempt.difficulty" /></span>
          <span class="hidden font-mono text-sm text-ink tabular-nums sm:block">
            <template v-if="attempt.status === 'COMPLETED'">{{ attempt.correctCount }}/{{ attempt.totalQuestions }} · {{ percent(attempt.accuracy) }}</template>
            <AppBadge v-else tone="warning">In progress</AppBadge>
          </span>
          <span class="hidden text-sm text-ink-muted tabular-nums sm:block">{{ duration(attempt.durationSeconds) }}</span>
          <span class="hidden text-right text-sm text-ink-subtle sm:block">{{ relativeTime(attempt.submittedAt ?? attempt.startedAt) }}</span>
        </RouterLink>
      </div>
      <EmptyState
        v-else
        :icon="History"
        title="No quizzes yet"
        description="Generate your first quiz. Your results and progress will appear here."
      >
        <AppButton variant="primary" :to="{ name: 'factory' }">Create your first quiz</AppButton>
      </EmptyState>
    </AppCard>
  </div>
</template>
