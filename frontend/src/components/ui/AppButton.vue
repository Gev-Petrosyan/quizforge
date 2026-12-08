<script setup lang="ts">
import { LoaderCircle } from '@lucide/vue'
import { computed } from 'vue'
import type { RouteLocationRaw } from 'vue-router'

type Variant = 'primary' | 'secondary' | 'ghost' | 'danger'
type Size = 'sm' | 'md' | 'lg'

const props = withDefaults(
  defineProps<{
    variant?: Variant
    size?: Size
    to?: RouteLocationRaw
    type?: 'button' | 'submit'
    loading?: boolean
    disabled?: boolean
    block?: boolean
  }>(),
  { variant: 'secondary', size: 'md', type: 'button', loading: false, disabled: false, block: false, to: undefined },
)

const VARIANTS: Record<Variant, string> = {
  primary:
    'bg-accent text-accent-ink font-semibold hover:bg-accent-hover active:bg-accent-press shadow-[0_8px_24px_-12px_rgb(60_207_145/0.6)]',
  secondary: 'bg-raised text-ink border border-line hover:bg-overlay hover:border-[#31415f] active:bg-surface',
  ghost: 'text-ink-muted hover:text-ink hover:bg-raised active:bg-surface',
  danger: 'bg-danger-soft text-danger border border-danger-line hover:bg-[rgb(244_122_125/0.2)] active:bg-danger-soft',
}

const SIZES: Record<Size, string> = {
  sm: 'h-8 px-3 text-[13px] gap-1.5',
  md: 'h-10 px-4 text-sm gap-2',
  lg: 'h-12 px-5 text-[15px] gap-2',
}

const inactive = computed(() => props.disabled || props.loading)
const classes = computed(() => [
  'inline-flex items-center justify-center rounded-[var(--radius-control)] font-medium whitespace-nowrap select-none',
  'transition-[background-color,border-color,color,transform] duration-150 active:translate-y-px',
  'disabled:pointer-events-none disabled:opacity-50 aria-disabled:pointer-events-none aria-disabled:opacity-50',
  VARIANTS[props.variant],
  SIZES[props.size],
  props.block ? 'w-full' : '',
])
</script>

<template>
  <RouterLink v-if="to && !inactive" :to="to" :class="classes">
    <slot />
  </RouterLink>
  <button v-else :type="type" :class="classes" :disabled="inactive" :aria-busy="loading || undefined">
    <LoaderCircle v-if="loading" class="size-4 animate-spin" aria-hidden="true" />
    <slot />
  </button>
</template>
