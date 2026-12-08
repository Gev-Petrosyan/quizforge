<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref, useId } from 'vue'

export interface TrendPoint {
  id: string | number
  /** Short x-axis label, e.g. a date. */
  label: string
  /** Value on a 0–1 scale. */
  value: number
  /** Extra tooltip lines. */
  details?: string[]
}

const props = withDefaults(
  defineProps<{
    points: TrendPoint[]
    /** Accessible name of the chart and caption of its data table. */
    label: string
    valueLabel: string
    formatValue?: (value: number) => string
    references?: { value: number; label: string }[]
    height?: number
  }>(),
  { formatValue: (value: number) => `${Math.round(value * 100)}%`, references: () => [], height: 240 },
)

const PAD = { top: 14, right: 18, bottom: 30, left: 44 }
const Y_TICKS = [0, 0.25, 0.5, 0.75, 1]
const MAX_X_LABELS = 6
const gradientId = useId()

const container = ref<HTMLElement | null>(null)
const width = ref(640)
const active = ref<number | null>(null)
let observer: ResizeObserver | null = null

onMounted(() => {
  if (!container.value) return
  observer = new ResizeObserver(([entry]) => {
    if (entry) width.value = Math.max(280, Math.round(entry.contentRect.width))
  })
  observer.observe(container.value)
})
onBeforeUnmount(() => observer?.disconnect())

const innerWidth = computed(() => width.value - PAD.left - PAD.right)
const innerHeight = computed(() => props.height - PAD.top - PAD.bottom)

function x(index: number): number {
  const count = props.points.length
  return count <= 1 ? innerWidth.value / 2 : (index * innerWidth.value) / (count - 1)
}
function y(value: number): number {
  return innerHeight.value * (1 - Math.max(0, Math.min(1, value)))
}

const coords = computed(() => props.points.map((point, index) => ({ x: x(index), y: y(point.value), point })))
const linePath = computed(() => coords.value.map((c, i) => `${i === 0 ? 'M' : 'L'}${c.x},${c.y}`).join(' '))
const areaPath = computed(() => {
  const first = coords.value[0]
  const last = coords.value.at(-1)
  if (!first || !last) return ''
  return `${linePath.value} L${last.x},${innerHeight.value} L${first.x},${innerHeight.value} Z`
})

const xLabels = computed(() => {
  const count = props.points.length
  const step = Math.max(1, Math.ceil(count / MAX_X_LABELS))
  return coords.value.filter((_, index) => index % step === 0 || index === count - 1)
    .filter((c, index, all) => index === all.length - 1 || all[index + 1]!.x - c.x > 48)
})

const activeCoord = computed(() => (active.value === null ? null : (coords.value[active.value] ?? null)))
const tooltipLeft = computed(() => {
  if (!activeCoord.value) return 0
  const half = 90
  return Math.min(Math.max(activeCoord.value.x + PAD.left, half), width.value - half)
})

function onPointerMove(event: PointerEvent) {
  const svg = event.currentTarget as SVGElement
  const localX = event.clientX - svg.getBoundingClientRect().left - PAD.left
  const count = props.points.length
  if (count === 0) return
  const step = count <= 1 ? 1 : innerWidth.value / (count - 1)
  active.value = Math.max(0, Math.min(count - 1, Math.round(localX / step)))
}

function onKeydown(event: KeyboardEvent) {
  const count = props.points.length
  if (count === 0) return
  const moves: Record<string, number> = { ArrowRight: 1, ArrowLeft: -1 }
  if (event.key === 'Home') active.value = 0
  else if (event.key === 'End') active.value = count - 1
  else if (event.key in moves) active.value = Math.max(0, Math.min(count - 1, (active.value ?? count - 1) + moves[event.key]!))
  else return
  event.preventDefault()
}
</script>

<template>
  <div ref="container" class="relative w-full select-none">
    <svg
      :width="width"
      :height="height"
      :viewBox="`0 0 ${width} ${height}`"
      class="block max-w-full touch-pan-y focus-visible:outline-offset-4"
      role="img"
      tabindex="0"
      :aria-label="`${label}. Use the left and right arrow keys to read each point.`"
      @pointermove="onPointerMove"
      @pointerleave="active = null"
      @keydown="onKeydown"
      @blur="active = null"
    >
      <defs>
        <linearGradient :id="gradientId" x1="0" x2="0" y1="0" y2="1">
          <stop offset="0%" stop-color="var(--color-accent)" stop-opacity="0.22" />
          <stop offset="100%" stop-color="var(--color-accent)" stop-opacity="0" />
        </linearGradient>
      </defs>
      <g :transform="`translate(${PAD.left},${PAD.top})`">
        <g aria-hidden="true">
          <g v-for="tick in Y_TICKS" :key="tick">
            <line :x1="0" :x2="innerWidth" :y1="y(tick)" :y2="y(tick)" stroke="var(--color-line-soft)" />
            <text :x="-10" :y="y(tick)" dy="0.32em" text-anchor="end" class="fill-ink-subtle font-mono text-[11px]">
              {{ formatValue(tick) }}
            </text>
          </g>
          <g v-for="reference in references" :key="reference.label">
            <line
              :x1="0"
              :x2="innerWidth"
              :y1="y(reference.value)"
              :y2="y(reference.value)"
              stroke="var(--color-ink-subtle)"
              stroke-dasharray="3 4"
              stroke-opacity="0.7"
            />
          </g>
          <text
            v-for="(c, index) in xLabels"
            :key="c.point.id"
            :x="c.x"
            :y="innerHeight + 20"
            :text-anchor="xLabels.length > 1 && index === 0 ? 'start' : index === xLabels.length - 1 && xLabels.length > 1 ? 'end' : 'middle'"
            class="fill-ink-subtle text-[11px]"
          >
            {{ c.point.label }}
          </text>
        </g>

        <path v-if="coords.length > 1" :d="areaPath" :fill="`url(#${gradientId})`" aria-hidden="true" />
        <path
          v-if="coords.length > 1"
          :d="linePath"
          fill="none"
          stroke="var(--color-accent)"
          stroke-width="2"
          stroke-linejoin="round"
          stroke-linecap="round"
          aria-hidden="true"
        />
        <line
          v-if="activeCoord"
          :x1="activeCoord.x"
          :x2="activeCoord.x"
          :y1="0"
          :y2="innerHeight"
          stroke="var(--color-ink-subtle)"
          stroke-opacity="0.6"
          aria-hidden="true"
        />
        <circle
          v-for="(c, index) in coords"
          :key="c.point.id"
          :cx="c.x"
          :cy="c.y"
          :r="active === index ? 6 : 4"
          fill="var(--color-accent)"
          stroke="var(--color-surface)"
          stroke-width="2"
          aria-hidden="true"
        />
        <!-- Transparent hit area: larger than the marks so hovering is forgiving. -->
        <rect :width="innerWidth + PAD.right" :height="innerHeight" fill="transparent" />
      </g>
    </svg>

    <div
      v-if="activeCoord"
      class="pointer-events-none absolute z-10 w-[180px] rounded-lg bg-overlay px-3 py-2 text-xs shadow-[var(--shadow-pop)]"
      :style="{ left: `${tooltipLeft}px`, top: `${activeCoord.y + PAD.top}px`, transform: 'translate(-50%, calc(-100% - 12px))' }"
      aria-hidden="true"
    >
      <p class="text-ink-subtle">{{ activeCoord.point.label }}</p>
      <p class="mt-0.5 text-ink">
        {{ valueLabel }} <span class="font-mono font-medium">{{ formatValue(activeCoord.point.value) }}</span>
      </p>
      <p v-for="line in activeCoord.point.details" :key="line" class="mt-0.5 text-ink-muted">{{ line }}</p>
    </div>
    <p v-if="references.length" class="mt-2 flex flex-wrap items-center gap-x-4 gap-y-1 pl-11 text-xs text-ink-subtle">
      <span v-for="reference in references" :key="reference.label" class="inline-flex items-center gap-2">
        <svg width="18" height="2" aria-hidden="true"><line x1="0" x2="18" y1="1" y2="1" stroke="var(--color-ink-subtle)" stroke-dasharray="3 4" /></svg>
        {{ reference.label }}
      </span>
    </p>
    <p class="sr-only" aria-live="polite">
      <template v-if="activeCoord">
        {{ activeCoord.point.label }}: {{ valueLabel }} {{ formatValue(activeCoord.point.value) }}.
        {{ activeCoord.point.details?.join('. ') }}
      </template>
    </p>

    <div class="sr-only">
    <table>
      <caption>{{ label }}</caption>
      <thead>
        <tr><th scope="col">Point</th><th scope="col">{{ valueLabel }}</th><th scope="col">Details</th></tr>
      </thead>
      <tbody>
        <tr v-for="point in points" :key="point.id">
          <td>{{ point.label }}</td>
          <td>{{ formatValue(point.value) }}</td>
          <td>{{ point.details?.join('. ') }}</td>
        </tr>
      </tbody>
    </table>
    </div>
  </div>
</template>
