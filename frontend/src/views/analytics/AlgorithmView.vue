<script setup lang="ts">
import { CircleAlert, ListRestart, RotateCcw, Save } from '@lucide/vue'
import { computed, reactive, ref, shallowRef, watch } from 'vue'

import { api } from '@/api'
import { toApiError, type ApiError } from '@/api/client'
import type { Parameters } from '@/api/types'
import AppButton from '@/components/ui/AppButton.vue'
import AppCard from '@/components/ui/AppCard.vue'
import ConfirmDialog from '@/components/ui/ConfirmDialog.vue'
import ErrorState from '@/components/ui/ErrorState.vue'
import SkeletonBlock from '@/components/ui/SkeletonBlock.vue'
import { useResource } from '@/composables/useResource'
import { useToast } from '@/composables/useToast'
import { LIMITS, complement, findViolations, previewMastery, sameParameters } from '@/lib/adaptationRules'
import { dateTime, decimal, relativeTime } from '@/lib/format'

const toast = useToast()
const overview = useResource(() => api.adaptationOverview())

const form = reactive<Parameters>({
  previousMasteryWeight: 0.75,
  latestAttemptWeight: 0.25,
  accuracyWeight: 0.8,
  streakWeight: 0.2,
  easyUpperThreshold: 0.4,
  hardLowerThreshold: 0.75,
  hysteresisMargin: 0.03,
  initialMastery: 0.5,
})
watch(
  () => overview.data.value,
  (data) => {
    if (data) Object.assign(form, data.parameters)
  },
)

// Paired weights always sum to 1: editing one sets its partner.
function setLatestWeight(value: number) {
  form.latestAttemptWeight = value
  form.previousMasteryWeight = complement(value)
}
function setAccuracyWeight(value: number) {
  form.accuracyWeight = value
  form.streakWeight = complement(value)
}

const violations = computed(() => findViolations(form))
const dirty = computed(() => (overview.data.value ? !sameParameters(form, overview.data.value.parameters) : false))
const atDefaults = computed(() => (overview.data.value ? sameParameters(overview.data.value.parameters, overview.data.value.defaults) : true))

const saving = ref(false)
const saveError = shallowRef<ApiError | null>(null)
async function save() {
  if (saving.value || violations.value.length || !dirty.value) return
  saving.value = true
  saveError.value = null
  try {
    overview.data.value = await api.updateSettings({ ...form })
    toast.success('Parameters saved. Your next quiz uses them.')
  } catch (cause) {
    saveError.value = toApiError(cause)
  } finally {
    saving.value = false
  }
}

function discard() {
  if (overview.data.value) Object.assign(form, overview.data.value.parameters)
  saveError.value = null
}

const restoreOpen = ref(false)
const restoring = ref(false)
async function restoreDefaults() {
  restoring.value = true
  try {
    overview.data.value = await api.restoreDefaultSettings()
    Object.assign(form, overview.data.value.parameters)
    toast.success('Default parameters restored. Mastery was not changed.')
    restoreOpen.value = false
  } catch (cause) {
    toast.error(toApiError(cause).message)
  } finally {
    restoring.value = false
  }
}

const resetOpen = ref(false)
const resetting = ref(false)
async function reset() {
  resetting.value = true
  try {
    const response = await api.resetAdaptation()
    toast.success(`Adaptation reset. ${response.topicsReset} topic${response.topicsReset === 1 ? '' : 's'} back to the starting state.`)
    resetOpen.value = false
    await overview.reload()
  } catch (cause) {
    toast.error(toApiError(cause).message)
  } finally {
    resetting.value = false
  }
}

/** What a single MEDIUM quiz would do to a topic at 0.50 mastery, with the saved and the edited parameters. */
const SCENARIOS = [
  { label: '5/5 correct', accuracy: 1, streak: 1 },
  { label: '3/5, streak of 2', accuracy: 0.6, streak: 0.4 },
  { label: '0/5 correct', accuracy: 0, streak: 0 },
]
const PREVIEW_START = 0.5
const PREVIEW_DIFFICULTY = 'MEDIUM'
const preview = computed(() =>
  SCENARIOS.map((scenario) => ({
    ...scenario,
    saved: overview.data.value ? previewMastery(overview.data.value.parameters, PREVIEW_START, scenario.accuracy, scenario.streak, PREVIEW_DIFFICULTY) : null,
    edited: violations.value.length ? null : previewMastery(form, PREVIEW_START, scenario.accuracy, scenario.streak, PREVIEW_DIFFICULTY),
  })),
)
</script>

<template>
  <ErrorState v-if="overview.error.value && !overview.data.value" :error="overview.error.value" title="Could not load the parameters" @retry="overview.reload" />

  <div v-else-if="!overview.data.value" class="space-y-6" aria-busy="true" aria-label="Loading parameters">
    <SkeletonBlock class="h-[420px]" />
    <SkeletonBlock class="h-40" />
  </div>

  <div v-else class="grid items-start gap-6 lg:grid-cols-[minmax(0,1fr)_340px]">
    <form class="min-w-0 space-y-6" novalidate @submit.prevent="save">
      <AppCard title="Mastery update" description="mastery = previous weight × old mastery + latest weight × attempt score">
        <div class="grid gap-5 sm:grid-cols-[minmax(0,1fr)_9rem]">
          <div>
            <label for="latest-weight" class="text-sm font-medium text-ink">Latest attempt weight</label>
            <p id="latest-weight-help" class="mt-0.5 text-[13px] text-ink-muted">
              How far one quiz moves mastery. Higher reacts faster to recent results but is noisier.
            </p>
            <input
              :value="form.latestAttemptWeight"
              type="range"
              class="mt-3 w-full accent-[var(--color-accent)]"
              :min="LIMITS.latestAttemptWeight.min"
              :max="LIMITS.latestAttemptWeight.max"
              step="0.01"
              aria-label="Latest attempt weight slider"
              @input="setLatestWeight(Number(($event.target as HTMLInputElement).value))"
            />
          </div>
          <div class="space-y-2">
            <input
              id="latest-weight"
              :value="form.latestAttemptWeight"
              type="number"
              class="field font-mono tabular-nums"
              :min="LIMITS.latestAttemptWeight.min"
              :max="LIMITS.latestAttemptWeight.max"
              step="0.01"
              aria-describedby="latest-weight-help"
              @input="setLatestWeight(Number(($event.target as HTMLInputElement).value))"
            />
            <p class="text-xs text-ink-subtle">Previous weight <span class="font-mono text-ink-muted">{{ decimal(form.previousMasteryWeight) }}</span></p>
          </div>
        </div>
      </AppCard>

      <AppCard title="Attempt score" description="attempt score = accuracy weight × accuracy + streak weight × streak score">
        <div class="grid gap-5 sm:grid-cols-[minmax(0,1fr)_9rem]">
          <div>
            <label for="accuracy-weight" class="text-sm font-medium text-ink">Accuracy weight</label>
            <p id="accuracy-weight-help" class="mt-0.5 text-[13px] text-ink-muted">
              Share of the score from the fraction answered correctly; the rest rewards the longest run of consecutive
              correct answers. At least 0.50, so accuracy always dominates.
            </p>
            <input
              :value="form.accuracyWeight"
              type="range"
              class="mt-3 w-full accent-[var(--color-accent)]"
              :min="LIMITS.accuracyWeight.min"
              :max="LIMITS.accuracyWeight.max"
              step="0.01"
              aria-label="Accuracy weight slider"
              @input="setAccuracyWeight(Number(($event.target as HTMLInputElement).value))"
            />
          </div>
          <div class="space-y-2">
            <input
              id="accuracy-weight"
              :value="form.accuracyWeight"
              type="number"
              class="field font-mono tabular-nums"
              :min="LIMITS.accuracyWeight.min"
              :max="LIMITS.accuracyWeight.max"
              step="0.01"
              aria-describedby="accuracy-weight-help"
              @input="setAccuracyWeight(Number(($event.target as HTMLInputElement).value))"
            />
            <p class="text-xs text-ink-subtle">Streak weight <span class="font-mono text-ink-muted">{{ decimal(form.streakWeight) }}</span></p>
          </div>
        </div>
      </AppCard>

      <AppCard title="Difficulty bands" description="Mastery below the EASY threshold suggests easy quizzes, above the HARD threshold hard ones.">
        <div class="grid gap-5 sm:grid-cols-3">
          <div>
            <label for="easy-threshold" class="text-sm font-medium text-ink">EASY below</label>
            <input id="easy-threshold" v-model.number="form.easyUpperThreshold" type="number" class="field mt-2 font-mono tabular-nums" min="0.05" max="0.95" step="0.01" />
          </div>
          <div>
            <label for="hard-threshold" class="text-sm font-medium text-ink">HARD above</label>
            <input id="hard-threshold" v-model.number="form.hardLowerThreshold" type="number" class="field mt-2 font-mono tabular-nums" min="0.05" max="0.95" step="0.01" />
          </div>
          <div>
            <label for="margin" class="text-sm font-medium text-ink">Hysteresis margin</label>
            <input id="margin" v-model.number="form.hysteresisMargin" type="number" class="field mt-2 font-mono tabular-nums" min="0" max="0.1" step="0.01" aria-describedby="margin-help" />
          </div>
        </div>
        <p id="margin-help" class="mt-3 text-[13px] text-ink-muted">
          The margin stops difficulty flipping back and forth: mastery must pass a threshold by this much before the level
          changes. Difficulty also moves at most one level per quiz.
        </p>
      </AppCard>

      <AppCard title="Starting point" description="Used for topics you have not practised yet, and after a reset.">
        <div class="max-w-[9rem]">
          <label for="initial-mastery" class="text-sm font-medium text-ink">Initial mastery</label>
          <input id="initial-mastery" v-model.number="form.initialMastery" type="number" class="field mt-2 font-mono tabular-nums" min="0.1" max="0.9" step="0.01" />
        </div>
      </AppCard>

      <div v-if="violations.length" role="alert" class="flex gap-3 rounded-[var(--radius-card)] border border-[rgb(242_187_85/0.35)] bg-warning-soft p-4 text-sm">
        <CircleAlert class="mt-0.5 size-4 shrink-0 text-warning" aria-hidden="true" />
        <ul class="space-y-0.5 text-ink">
          <li v-for="violation in violations" :key="violation">{{ violation }}</li>
        </ul>
      </div>
      <ErrorState v-if="saveError" :error="saveError" title="The server rejected these parameters" compact />

      <div
        class="z-10 flex flex-wrap items-center justify-between gap-3 rounded-[var(--radius-card)] border border-line bg-surface/95 p-3 backdrop-blur"
        :class="dirty ? 'sticky bottom-20 shadow-[var(--shadow-pop)] lg:bottom-4' : ''"
      >
        <p class="px-2 text-[13px] text-ink-muted">
          {{ dirty ? 'Unsaved changes. Existing mastery is not recalculated; only future quizzes use new values.' : 'Saved values are in effect.' }}
        </p>
        <div class="flex gap-2">
          <AppButton v-if="dirty" variant="ghost" :disabled="saving" @click="discard">Discard</AppButton>
          <AppButton type="submit" variant="primary" :loading="saving" :disabled="!dirty || violations.length > 0">
            <Save v-if="!saving" class="size-4" aria-hidden="true" /> Save parameters
          </AppButton>
        </div>
      </div>
    </form>

    <aside class="space-y-6 lg:sticky lg:top-10">
      <AppCard title="What one quiz would do" description="A MEDIUM quiz, starting from 0.50 mastery">
        <table class="w-full text-sm">
          <thead class="text-xs text-ink-subtle">
            <tr>
              <th scope="col" class="pb-2 text-left font-medium">Quiz</th>
              <th scope="col" class="pb-2 text-right font-medium">Saved</th>
              <th scope="col" class="pb-2 text-right font-medium">Edited</th>
            </tr>
          </thead>
          <tbody class="font-mono tabular-nums">
            <tr v-for="row in preview" :key="row.label" class="border-t border-line-soft">
              <th scope="row" class="py-2 text-left font-sans font-normal text-ink-muted">{{ row.label }}</th>
              <td class="py-2 text-right text-ink-muted">{{ row.saved === null ? '—' : decimal(row.saved) }}</td>
              <td class="py-2 text-right" :class="dirty ? 'text-accent' : 'text-ink'">{{ row.edited === null ? '—' : decimal(row.edited) }}</td>
            </tr>
          </tbody>
        </table>
      </AppCard>

      <AppCard title="Status">
        <dl class="space-y-2 text-sm">
          <div class="flex justify-between gap-3"><dt class="text-ink-subtle">Adaptation epoch</dt><dd class="font-mono text-ink">{{ overview.data.value.epoch }}</dd></div>
          <div class="flex justify-between gap-3"><dt class="text-ink-subtle">Last reset</dt><dd class="text-ink">{{ overview.data.value.lastResetAt ? relativeTime(overview.data.value.lastResetAt) : 'Never' }}</dd></div>
          <div class="flex justify-between gap-3"><dt class="text-ink-subtle">Parameters updated</dt><dd class="text-right text-ink">{{ dateTime(overview.data.value.updatedAt) }}</dd></div>
        </dl>
        <AppButton class="mt-5" block :disabled="atDefaults && !dirty" @click="restoreOpen = true">
          <RotateCcw class="size-4" aria-hidden="true" /> Restore default parameters
        </AppButton>
      </AppCard>

      <section class="rounded-[var(--radius-card)] border border-danger-line p-5" aria-labelledby="reset-title">
        <h2 id="reset-title" class="text-[15px] font-semibold text-ink">Reset adaptation</h2>
        <p class="mt-1 text-[13px] text-ink-muted">
          Start over: every topic returns to the initial mastery and difficulty, and parameters return to their defaults.
          Your quiz attempts and history are kept.
        </p>
        <AppButton class="mt-4" variant="danger" block @click="resetOpen = true">
          <ListRestart class="size-4" aria-hidden="true" /> Reset adaptation…
        </AppButton>
      </section>
    </aside>

    <ConfirmDialog
      :open="restoreOpen"
      title="Restore default parameters?"
      confirm-label="Restore defaults"
      :busy="restoring"
      @cancel="restoreOpen = false"
      @confirm="restoreDefaults"
    >
      <p>
        Weights 0.75 / 0.25 and 0.80 / 0.20, bands 0.40 and 0.75, margin 0.03, initial mastery 0.50. Unsaved edits are
        discarded. Your current mastery and difficulty stay as they are.
      </p>
    </ConfirmDialog>

    <ConfirmDialog
      :open="resetOpen"
      title="Reset adaptation?"
      confirm-label="Reset adaptation"
      tone="danger"
      :busy="resetting"
      @cancel="resetOpen = false"
      @confirm="reset"
    >
      <p>This will:</p>
      <ul class="list-disc space-y-1 pl-5">
        <li>set mastery for every topic back to 0.50 and the next difficulty to Medium;</li>
        <li>restore the default parameters;</li>
        <li>start a new adaptation epoch, so charts and recommendations start fresh.</li>
      </ul>
      <p class="text-ink">Quiz attempts, results and the adaptation history are kept and stay visible in History.</p>
    </ConfirmDialog>
  </div>
</template>
