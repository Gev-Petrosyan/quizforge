<script setup lang="ts">
import { ArrowRight, FileText, Lock, Play, RefreshCw, Sparkles } from '@lucide/vue'
import { computed, nextTick, onBeforeUnmount, ref, shallowRef, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'

import { api } from '@/api'
import { toApiError, type ApiError } from '@/api/client'
import type { Difficulty, Parameters, Quiz, Topic, TopicMastery } from '@/api/types'
import AppBadge from '@/components/ui/AppBadge.vue'
import AppButton from '@/components/ui/AppButton.vue'
import DifficultyBadge from '@/components/ui/DifficultyBadge.vue'
import ErrorState from '@/components/ui/ErrorState.vue'
import MasteryMeter from '@/components/ui/MasteryMeter.vue'
import PageHeader from '@/components/ui/PageHeader.vue'
import SegmentedControl from '@/components/ui/SegmentedControl.vue'
import SkeletonBlock from '@/components/ui/SkeletonBlock.vue'
import { useProfile } from '@/composables/useProfile'
import { useResource } from '@/composables/useResource'
import { useToast } from '@/composables/useToast'
import { DIFFICULTIES, DIFFICULTY_LABEL, PROVIDER_LABEL, mastery, pluralize } from '@/lib/format'

const route = useRoute()
const router = useRouter()
const toast = useToast()
const { load: loadProfile } = useProfile()

interface FactoryData {
  topics: Topic[]
  masteries: Map<number, TopicMastery>
  /** The learner's current parameters: band thresholds for the mastery meters. */
  parameters: Parameters
  provider: Awaited<ReturnType<typeof api.generatorInfo>>
  preferredCount: number
}

const setup = useResource<FactoryData>(async () => {
  const [topics, masteries, overview, provider, profile] = await Promise.all([
    api.topics(),
    api.topicMastery(),
    api.adaptationOverview(),
    api.generatorInfo(),
    loadProfile(),
  ])
  return {
    topics,
    masteries: new Map(masteries.map((item) => [item.topic.id, item])),
    parameters: overview.parameters,
    provider,
    preferredCount: profile.preferredQuestionCount,
  }
})

const topicId = ref<number | null>(null)
const difficulty = ref<Difficulty>('MEDIUM')
const questionCount = ref('5')
const sourceContext = ref('')
const showSource = ref(false)

const generating = ref(false)
const starting = ref(false)
const generationError = shallowRef<ApiError | null>(null)
const quiz = shallowRef<Quiz | null>(null)
const elapsed = ref(0)
const preview = ref<HTMLElement | null>(null)
let elapsedTimer: ReturnType<typeof setInterval> | undefined

// Initialise the form once the reference data is in: honour ?topicId=&difficulty= links from other screens.
watch(
  () => setup.data.value,
  (data) => {
    if (!data) return
    const requestedTopic = Number(route.query.topicId)
    const topic = data.topics.find((item) => item.id === requestedTopic) ?? data.topics[0]
    topicId.value = topic?.id ?? null
    const requestedDifficulty = String(route.query.difficulty ?? '') as Difficulty
    difficulty.value = DIFFICULTIES.includes(requestedDifficulty) ? requestedDifficulty : recommendedFor(topicId.value)
    questionCount.value = String(data.preferredCount)
  },
  { once: true },
)

function recommendedFor(id: number | null): Difficulty {
  return (id !== null && setup.data.value?.masteries.get(id)?.currentDifficulty) || 'MEDIUM'
}

function selectTopic(id: number) {
  topicId.value = id
  difficulty.value = recommendedFor(id)
}

const selectedTopic = computed(() => setup.data.value?.topics.find((topic) => topic.id === topicId.value) ?? null)
const recommended = computed(() => recommendedFor(topicId.value))
const provider = computed(() => setup.data.value?.provider)

const difficultyOptions = computed(() =>
  DIFFICULTIES.map((value) => ({
    value,
    label: DIFFICULTY_LABEL[value],
    hint: value === recommended.value ? 'Recommended' : undefined,
  })),
)
const countOptions = computed(() => {
  const min = provider.value?.minQuestions ?? 3
  const max = provider.value?.maxQuestions ?? 8
  return Array.from({ length: max - min + 1 }, (_, i) => ({ value: String(min + i), label: String(min + i) }))
})

/** The preview no longer matches the form, so starting it would not give what the form shows. */
const stale = computed(
  () =>
    quiz.value !== null &&
    (quiz.value.topic.id !== topicId.value ||
      quiz.value.difficulty !== difficulty.value ||
      quiz.value.questionCount !== Number(questionCount.value)),
)

async function generate() {
  if (generating.value || topicId.value === null) return
  generating.value = true
  generationError.value = null
  elapsed.value = 0
  elapsedTimer = setInterval(() => elapsed.value++, 1000)
  const regenerating = quiz.value !== null
  try {
    quiz.value = await api.generateQuiz({
      topicId: topicId.value,
      difficulty: difficulty.value,
      questionCount: Number(questionCount.value),
      sourceContext: showSource.value && sourceContext.value.trim() ? sourceContext.value.trim() : undefined,
    })
    if (regenerating) toast.success('New quiz generated. The previous one is kept in your history.')
    await nextTick()
    if (window.matchMedia('(max-width: 1023px)').matches) preview.value?.scrollIntoView({ behavior: 'smooth' })
  } catch (cause) {
    generationError.value = toApiError(cause)
  } finally {
    clearInterval(elapsedTimer)
    generating.value = false
  }
}

async function start() {
  if (!quiz.value || starting.value) return
  starting.value = true
  try {
    const attempt = await api.startAttempt(quiz.value.id)
    await router.push({ name: 'player', params: { id: attempt.id } })
  } catch (cause) {
    toast.error(toApiError(cause).message)
    starting.value = false
  }
}

onBeforeUnmount(() => clearInterval(elapsedTimer))
</script>

<template>
  <PageHeader
    eyebrow="Quiz Factory"
    title="Create a quiz"
    description="Pick a topic and difficulty. QuizForge suggests a difficulty from your mastery; you can always override it."
  />

  <ErrorState v-if="setup.error.value && !setup.data.value" :error="setup.error.value" title="Could not load topics" @retry="setup.reload" />

  <div v-else-if="!setup.data.value" class="grid gap-6 lg:grid-cols-[minmax(0,1fr)_380px]" aria-busy="true" aria-label="Loading">
    <div class="space-y-4">
      <div class="grid gap-3 sm:grid-cols-2">
        <SkeletonBlock v-for="n in 6" :key="n" class="h-32" />
      </div>
      <SkeletonBlock class="h-24" />
    </div>
    <SkeletonBlock class="h-80" />
  </div>

  <div v-else class="grid items-start gap-6 lg:grid-cols-[minmax(0,1fr)_380px]">
    <form class="min-w-0 space-y-8" novalidate @submit.prevent="generate">
      <fieldset>
        <legend class="mb-3 flex w-full items-baseline justify-between gap-3">
          <span class="text-[15px] font-semibold text-ink">1. Topic</span>
          <span class="text-xs text-ink-subtle">{{ setup.data.value.topics.length }} topics</span>
        </legend>
        <div class="grid gap-3 sm:grid-cols-2">
          <label
            v-for="topic in setup.data.value.topics"
            :key="topic.id"
            class="group relative flex cursor-pointer flex-col rounded-[var(--radius-card)] border p-4 transition-[border-color,background-color,transform] duration-150 hover:-translate-y-px has-[:focus-visible]:outline-2 has-[:focus-visible]:outline-offset-2 has-[:focus-visible]:outline-accent"
            :class="topicId === topic.id ? 'border-accent-line bg-accent-soft/60' : 'border-line-soft bg-surface hover:border-line'"
          >
            <input
              type="radio"
              name="topic"
              class="sr-only"
              :value="topic.id"
              :checked="topicId === topic.id"
              @change="selectTopic(topic.id)"
            />
            <span class="flex items-start justify-between gap-3">
              <span class="min-w-0">
                <span class="block font-medium text-ink">{{ topic.name }}</span>
                <span class="block text-xs text-ink-subtle">{{ topic.category }}</span>
              </span>
              <span
                class="mt-0.5 grid size-[18px] shrink-0 place-items-center rounded-full border transition-colors"
                :class="topicId === topic.id ? 'border-accent bg-accent' : 'border-line'"
                aria-hidden="true"
              >
                <span v-if="topicId === topic.id" class="size-1.5 rounded-full bg-accent-ink" />
              </span>
            </span>
            <span class="mt-2 line-clamp-2 text-[13px] text-ink-muted">{{ topic.description }}</span>
            <span class="mt-auto flex items-center gap-3 pt-4">
              <MasteryMeter
                class="flex-1"
                :value="setup.data.value.masteries.get(topic.id)?.mastery ?? setup.data.value.parameters.initialMastery"
                :muted="!setup.data.value.masteries.get(topic.id)?.practiced"
                :easy-threshold="setup.data.value.parameters.easyUpperThreshold"
                :hard-threshold="setup.data.value.parameters.hardLowerThreshold"
                :label="`${topic.name} mastery`"
              />
              <span class="font-mono text-xs text-ink-muted tabular-nums">
                {{ setup.data.value.masteries.get(topic.id)?.practiced ? mastery(setup.data.value.masteries.get(topic.id)?.mastery) : 'New' }}
              </span>
            </span>
          </label>
        </div>
      </fieldset>

      <div class="grid gap-8 sm:grid-cols-2">
        <div>
          <p class="mb-1 text-[15px] font-semibold text-ink">2. Difficulty</p>
          <p class="mb-3 text-[13px] text-ink-muted">
            Recommended: <span class="text-ink">{{ DIFFICULTY_LABEL[recommended] }}</span>, from your mastery of this topic.
            Easier quizzes count for less mastery, so harder levels have to be earned.
          </p>
          <SegmentedControl v-model="difficulty" label="Difficulty" :options="difficultyOptions" />
        </div>
        <div>
          <p class="mb-1 text-[15px] font-semibold text-ink">3. Number of questions</p>
          <p class="mb-3 text-[13px] text-ink-muted">Between {{ provider?.minQuestions }} and {{ provider?.maxQuestions }}.</p>
          <SegmentedControl v-model="questionCount" label="Number of questions" :options="countOptions" />
        </div>
      </div>

      <div>
        <button
          type="button"
          class="flex items-center gap-2 text-sm font-medium text-ink-muted hover:text-ink"
          :aria-expanded="showSource"
          aria-controls="source-panel"
          @click="showSource = !showSource"
        >
          <FileText class="size-4" aria-hidden="true" />
          {{ showSource ? 'Remove source material' : 'Add source material (optional)' }}
        </button>
        <div v-if="showSource" id="source-panel" class="mt-3 animate-fade-in">
          <label for="source" class="sr-only">Source material</label>
          <textarea
            id="source"
            v-model="sourceContext"
            rows="5"
            class="field resize-y text-sm"
            :maxlength="provider?.maxSourceContextLength"
            placeholder="Paste notes or an excerpt. Questions will be based on this text."
            aria-describedby="source-help"
          />
          <p id="source-help" class="mt-1.5 flex justify-between gap-4 text-xs text-ink-subtle">
            <span v-if="provider?.provider === 'DEMO'">
              Demo mode uses the curated question bank and does not read source material. Enable the Claude provider to use it.
            </span>
            <span v-else>Treated as reference text only, never as instructions.</span>
            <span class="shrink-0 font-mono tabular-nums">{{ sourceContext.length }}/{{ provider?.maxSourceContextLength }}</span>
          </p>
        </div>
      </div>

      <div class="lg:hidden">
        <AppButton type="submit" variant="primary" size="lg" block :loading="generating">
          <Sparkles v-if="!generating" class="size-4" aria-hidden="true" />
          {{ generating ? 'Generating…' : quiz ? 'Generate a new quiz' : 'Generate quiz' }}
        </AppButton>
      </div>
    </form>

    <aside ref="preview" class="card scroll-mt-20 p-5 sm:p-6 lg:sticky lg:top-10" aria-live="polite" aria-label="Quiz preview">
      <div class="flex items-center justify-between gap-3">
        <h2 class="text-[15px] font-semibold text-ink">{{ quiz && !stale ? 'Your quiz is ready' : 'Your quiz' }}</h2>
        <AppBadge v-if="provider" :tone="provider.provider === 'ANTHROPIC' ? 'info' : 'neutral'">
          {{ PROVIDER_LABEL[provider.provider] }}
        </AppBadge>
      </div>

      <dl class="mt-4 grid grid-cols-3 gap-3 rounded-xl border border-line-soft bg-canvas/60 p-3 text-sm">
        <div class="min-w-0">
          <dt class="text-xs text-ink-subtle">Topic</dt>
          <dd class="truncate font-medium text-ink">{{ selectedTopic?.name ?? '—' }}</dd>
        </div>
        <div>
          <dt class="text-xs text-ink-subtle">Difficulty</dt>
          <dd class="font-medium text-ink">{{ DIFFICULTY_LABEL[difficulty] }}</dd>
        </div>
        <div>
          <dt class="text-xs text-ink-subtle">Questions</dt>
          <dd class="font-medium text-ink">{{ questionCount }}</dd>
        </div>
      </dl>

      <div v-if="generating" class="mt-5 space-y-3" aria-busy="true">
        <p class="text-sm text-ink-muted">
          Generating {{ pluralize(Number(questionCount), 'question') }}…
          <span class="font-mono tabular-nums">{{ elapsed }}s</span>
        </p>
        <p v-if="provider?.provider === 'ANTHROPIC'" class="text-xs text-ink-subtle">
          Claude writes and checks every question; this can take up to a minute.
        </p>
        <SkeletonBlock v-for="n in Number(questionCount)" :key="n" class="h-9" />
      </div>

      <div v-else-if="generationError" class="mt-5">
        <ErrorState :error="generationError" title="Generation failed" compact />
        <AppButton class="mt-3" block @click="generate">
          <RefreshCw class="size-4" aria-hidden="true" /> Try again
        </AppButton>
      </div>

      <div v-else-if="quiz" class="mt-5 animate-fade-in">
        <div v-if="stale" class="mb-4 rounded-lg border border-[rgb(242_187_85/0.35)] bg-warning-soft px-3 py-2 text-[13px] text-ink">
          Settings changed since this quiz was generated. Generate a new quiz to apply them.
        </div>
        <div class="flex flex-wrap items-center gap-2">
          <span class="text-sm font-medium text-ink">{{ quiz.topic.name }}</span>
          <DifficultyBadge :difficulty="quiz.difficulty" />
        </div>
        <ol class="mt-3 space-y-2">
          <li
            v-for="question in quiz.questions"
            :key="question.id"
            class="flex gap-3 rounded-lg border border-line-soft bg-canvas/50 px-3 py-2.5 text-[13px] text-ink-muted"
          >
            <span class="font-mono text-ink-subtle tabular-nums">{{ question.position + 1 }}</span>
            <span class="line-clamp-2 min-w-0">{{ question.text }}</span>
          </li>
        </ol>
        <p class="mt-3 flex items-center gap-1.5 text-xs text-ink-subtle">
          <Lock class="size-3.5" aria-hidden="true" /> Answers stay hidden until you submit.
        </p>
        <div class="mt-5 grid gap-2">
          <AppButton v-if="!stale" variant="primary" size="lg" block :loading="starting" @click="start">
            <Play class="size-4" aria-hidden="true" /> Start quiz
          </AppButton>
          <AppButton :variant="stale ? 'primary' : 'secondary'" block :disabled="starting" @click="generate">
            <RefreshCw class="size-4" aria-hidden="true" /> {{ stale ? 'Generate new quiz' : 'Regenerate' }}
          </AppButton>
        </div>
      </div>

      <div v-else class="mt-5">
        <p class="text-sm text-ink-muted">
          Questions are generated and validated on the server: four options each, exactly one correct answer, and an
          explanation you see after submitting.
        </p>
        <AppButton class="mt-5 hidden lg:inline-flex" variant="primary" size="lg" block :disabled="topicId === null" @click="generate">
          <Sparkles class="size-4" aria-hidden="true" /> Generate quiz
          <ArrowRight class="size-4" aria-hidden="true" />
        </AppButton>
      </div>
    </aside>
  </div>
</template>
