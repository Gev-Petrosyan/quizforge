<script setup lang="ts">
import { ArrowLeft, ArrowRight, Check, Keyboard, Timer, TimerOff, X } from '@lucide/vue'
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useRouter } from 'vue-router'

import { api } from '@/api'
import { toApiError } from '@/api/client'
import type { SubmittedAnswer } from '@/api/types'
import BrandMark from '@/components/layout/BrandMark.vue'
import AppButton from '@/components/ui/AppButton.vue'
import ConfirmDialog from '@/components/ui/ConfirmDialog.vue'
import DifficultyBadge from '@/components/ui/DifficultyBadge.vue'
import ErrorState from '@/components/ui/ErrorState.vue'
import SkeletonBlock from '@/components/ui/SkeletonBlock.vue'
import { useProfile } from '@/composables/useProfile'
import { useResource } from '@/composables/useResource'
import { useToast } from '@/composables/useToast'
import { clock, pluralize } from '@/lib/format'

const props = defineProps<{ id: number }>()
const router = useRouter()
const toast = useToast()
const { profile, load: loadProfile, update: updateProfile } = useProfile()

const OPTION_KEYS = ['A', 'B', 'C', 'D']
const storageKey = `quizforge.attempt.${props.id}`

const { data: attempt, error, reload } = useResource(() => api.attempt(props.id))

/** questionId -> optionId. Kept in sessionStorage so a refresh does not lose progress. */
const answers = ref<Record<number, number>>({})
const index = ref(0)
const submitting = ref(false)
const confirmOpen = ref(false)
const now = ref(Date.now())
let ticker: ReturnType<typeof setInterval> | undefined

watch(attempt, (value) => {
  if (!value) return
  if (value.status === 'COMPLETED') {
    void router.replace({ name: 'results', params: { id: value.id } })
    return
  }
  try {
    const saved = JSON.parse(sessionStorage.getItem(storageKey) ?? 'null') as { answers: Record<number, number>; index: number } | null
    if (saved) {
      const validIds = new Set(value.questions.map((q) => q.id))
      answers.value = Object.fromEntries(Object.entries(saved.answers).filter(([qid]) => validIds.has(Number(qid))))
      index.value = Math.min(Math.max(0, saved.index), value.questions.length - 1)
    }
  } catch {
    sessionStorage.removeItem(storageKey)
  }
})

watch(
  [answers, index],
  () => {
    if (attempt.value?.status === 'IN_PROGRESS') {
      sessionStorage.setItem(storageKey, JSON.stringify({ answers: answers.value, index: index.value }))
    }
  },
  { deep: true },
)

const questions = computed(() => attempt.value?.questions ?? [])
const question = computed(() => questions.value[index.value])
const total = computed(() => questions.value.length)
const answeredCount = computed(() => questions.value.filter((q) => answers.value[q.id] !== undefined).length)
const unanswered = computed(() => total.value - answeredCount.value)
const isLast = computed(() => index.value === total.value - 1)
const elapsedSeconds = computed(() =>
  attempt.value ? Math.max(0, Math.floor((now.value - new Date(attempt.value.startedAt).getTime()) / 1000)) : 0,
)
const timerVisible = computed(() => profile.value?.timerEnabled ?? true)

function select(optionId: number) {
  if (!question.value || submitting.value) return
  answers.value = { ...answers.value, [question.value.id]: optionId }
}

function go(to: number) {
  index.value = Math.max(0, Math.min(total.value - 1, to))
}

function requestSubmit() {
  if (submitting.value) return
  if (unanswered.value > 0) confirmOpen.value = true
  else void submit()
}

async function submit() {
  if (submitting.value || !attempt.value) return
  submitting.value = true
  const payload: SubmittedAnswer[] = Object.entries(answers.value).map(([questionId, optionId]) => ({
    questionId: Number(questionId),
    optionId,
  }))
  try {
    await api.submitAttempt(attempt.value.id, payload)
    sessionStorage.removeItem(storageKey)
    await router.replace({ name: 'results', params: { id: attempt.value.id } })
  } catch (cause) {
    const apiError = toApiError(cause)
    if (apiError.code === 'ATTEMPT_ALREADY_SUBMITTED') {
      sessionStorage.removeItem(storageKey)
      await router.replace({ name: 'results', params: { id: attempt.value.id } })
      return
    }
    toast.error(apiError.message)
    submitting.value = false
    confirmOpen.value = false
  }
}

async function toggleTimer() {
  try {
    await updateProfile({ timerEnabled: !timerVisible.value })
  } catch (cause) {
    toast.error(toApiError(cause).message)
  }
}

function onKeydown(event: KeyboardEvent) {
  if (!question.value || submitting.value || confirmOpen.value) return
  if (event.altKey || event.ctrlKey || event.metaKey) return
  // Not a cast: an event dispatched on document or window has a target without closest() / matches().
  const target = event.target instanceof Element ? event.target : null
  if (target?.closest('input[type="text"], textarea')) return
  const optionIndex = ['1', '2', '3', '4'].indexOf(event.key)
  const keyIndex = OPTION_KEYS.indexOf(event.key.toUpperCase())
  const chosen = optionIndex >= 0 ? optionIndex : keyIndex
  if (chosen >= 0 && question.value.options[chosen]) {
    select(question.value.options[chosen].id)
    event.preventDefault()
  } else if (event.key === 'ArrowRight' && !target?.matches('input[type="radio"]') && !isLast.value) {
    go(index.value + 1)
  } else if (event.key === 'ArrowLeft' && !target?.matches('input[type="radio"]')) {
    go(index.value - 1)
  }
}

onMounted(() => {
  void loadProfile().catch(() => undefined)
  ticker = setInterval(() => (now.value = Date.now()), 1000)
  window.addEventListener('keydown', onKeydown)
})
onBeforeUnmount(() => {
  clearInterval(ticker)
  window.removeEventListener('keydown', onKeydown)
})
</script>

<template>
  <div class="flex min-h-dvh flex-col">
    <header class="sticky top-0 z-20 border-b border-line-soft bg-canvas/90 backdrop-blur">
      <div class="mx-auto flex h-14 w-full max-w-3xl items-center justify-between gap-3 px-4 sm:px-6">
        <RouterLink :to="{ name: 'dashboard' }" class="hidden sm:block" aria-label="QuizForge home"><BrandMark /></RouterLink>
        <div v-if="attempt" class="flex min-w-0 items-center gap-2">
          <span class="truncate text-sm font-medium text-ink">{{ attempt.topic.name }}</span>
          <DifficultyBadge :difficulty="attempt.difficulty" />
        </div>
        <div class="flex shrink-0 items-center gap-1">
          <button
            v-if="attempt"
            type="button"
            class="flex h-8 items-center gap-1.5 rounded-md px-2 font-mono text-sm text-ink-muted tabular-nums hover:bg-raised hover:text-ink"
            :aria-label="timerVisible ? `Elapsed time ${clock(elapsedSeconds)}. Hide timer` : 'Show timer'"
            :aria-pressed="timerVisible"
            @click="toggleTimer"
          >
            <component :is="timerVisible ? Timer : TimerOff" class="size-4" aria-hidden="true" />
            <span v-if="timerVisible" aria-hidden="true">{{ clock(elapsedSeconds) }}</span>
          </button>
          <AppButton variant="ghost" size="sm" :to="{ name: 'factory' }" aria-label="Leave quiz; progress is saved in this tab">
            <X class="size-4" aria-hidden="true" />
            <span class="hidden sm:inline">Exit</span>
          </AppButton>
        </div>
      </div>
      <div
        class="h-0.5 bg-line-soft"
        role="progressbar"
        :aria-valuenow="answeredCount"
        :aria-valuemax="total"
        aria-valuemin="0"
        :aria-label="`${answeredCount} of ${total} answered`"
      >
        <div class="h-full bg-accent transition-[width] duration-300" :style="{ width: total ? `${(answeredCount / total) * 100}%` : '0%' }" />
      </div>
    </header>

    <main id="main" class="mx-auto w-full max-w-3xl flex-1 px-4 py-8 sm:px-6 sm:py-12">
      <ErrorState v-if="error && !attempt" :error="error" title="Could not load this quiz" @retry="reload" />

      <div v-else-if="!attempt || attempt.status === 'COMPLETED'" class="space-y-4" aria-busy="true" aria-label="Loading quiz">
        <SkeletonBlock class="h-5 w-32" />
        <SkeletonBlock class="h-16" />
        <SkeletonBlock v-for="n in 4" :key="n" class="h-16" />
      </div>

      <template v-else-if="question">
        <div class="flex items-center justify-between gap-4">
          <p class="text-sm text-ink-muted">
            Question <span class="font-mono text-ink tabular-nums">{{ index + 1 }}</span> of
            <span class="font-mono tabular-nums">{{ total }}</span>
          </p>
          <p class="text-sm text-ink-subtle">{{ answeredCount }} answered</p>
        </div>

        <fieldset :key="question.id" class="mt-4 animate-rise-in">
          <legend class="text-xl leading-snug font-semibold text-ink sm:text-2xl">{{ question.text }}</legend>
          <div class="mt-6 space-y-3">
            <label
              v-for="(option, optionIndex) in question.options"
              :key="option.id"
              class="group flex cursor-pointer items-start gap-4 rounded-[var(--radius-card)] border p-4 transition-[border-color,background-color] duration-150 has-[:focus-visible]:outline-2 has-[:focus-visible]:outline-offset-2 has-[:focus-visible]:outline-accent sm:p-5"
              :class="answers[question.id] === option.id ? 'border-accent bg-accent-soft' : 'border-line-soft bg-surface hover:border-line hover:bg-raised'"
            >
              <input
                type="radio"
                class="sr-only"
                :name="`question-${question.id}`"
                :value="option.id"
                :checked="answers[question.id] === option.id"
                :disabled="submitting"
                @change="select(option.id)"
              />
              <span
                class="grid size-7 shrink-0 place-items-center rounded-lg border font-mono text-[13px] font-medium transition-colors"
                :class="answers[question.id] === option.id ? 'border-accent bg-accent text-accent-ink' : 'border-line text-ink-muted group-hover:text-ink'"
                aria-hidden="true"
              >
                <Check v-if="answers[question.id] === option.id" class="size-4" />
                <template v-else>{{ OPTION_KEYS[optionIndex] }}</template>
              </span>
              <span class="pt-0.5 text-[15px] text-ink">{{ option.text }}</span>
            </label>
          </div>
        </fieldset>

        <nav class="mt-8 flex items-center justify-between gap-3" aria-label="Question navigation">
          <AppButton :disabled="index === 0 || submitting" @click="go(index - 1)">
            <ArrowLeft class="size-4" aria-hidden="true" /> Previous
          </AppButton>
          <AppButton v-if="!isLast" variant="primary" :disabled="submitting" @click="go(index + 1)">
            Next <ArrowRight class="size-4" aria-hidden="true" />
          </AppButton>
          <AppButton v-else variant="primary" :loading="submitting" @click="requestSubmit">
            <Check v-if="!submitting" class="size-4" aria-hidden="true" />
            {{ submitting ? 'Submitting…' : 'Submit quiz' }}
          </AppButton>
        </nav>

        <div class="mt-8 flex flex-wrap justify-center gap-2" role="group" aria-label="Jump to question">
          <button
            v-for="(item, itemIndex) in questions"
            :key="item.id"
            type="button"
            class="grid size-9 place-items-center rounded-lg border font-mono text-[13px] tabular-nums transition-colors"
            :class="[
              itemIndex === index ? 'border-accent text-ink' : 'border-line-soft',
              answers[item.id] !== undefined ? 'bg-accent-soft text-accent' : 'bg-surface text-ink-subtle hover:text-ink',
            ]"
            :aria-label="`Question ${itemIndex + 1}, ${answers[item.id] !== undefined ? 'answered' : 'not answered'}`"
            :aria-current="itemIndex === index ? 'step' : undefined"
            :disabled="submitting"
            @click="go(itemIndex)"
          >
            {{ itemIndex + 1 }}
          </button>
        </div>

        <p class="mt-8 hidden items-center justify-center gap-2 text-xs text-ink-subtle sm:flex">
          <Keyboard class="size-3.5" aria-hidden="true" />
          Press 1–4 or A–D to answer, ← → to move between questions
        </p>
      </template>
    </main>

    <ConfirmDialog
      :open="confirmOpen"
      title="Submit with unanswered questions?"
      confirm-label="Submit anyway"
      :busy="submitting"
      @cancel="confirmOpen = false"
      @confirm="submit"
    >
      <p>
        You have {{ pluralize(unanswered, 'unanswered question') }}. Unanswered questions count as incorrect and break
        your streak.
      </p>
    </ConfirmDialog>
  </div>
</template>
