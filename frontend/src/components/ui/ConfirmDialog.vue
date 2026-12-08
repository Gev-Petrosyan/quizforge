<script setup lang="ts">
import { X } from '@lucide/vue'
import { ref, useId, watch } from 'vue'

import AppButton from './AppButton.vue'

const props = withDefaults(
  defineProps<{
    open: boolean
    title: string
    confirmLabel: string
    tone?: 'primary' | 'danger'
    busy?: boolean
  }>(),
  { tone: 'primary', busy: false },
)
const emit = defineEmits<{ confirm: []; cancel: [] }>()

// The native <dialog> gives a real modal: focus is trapped, Escape closes it, the page behind is inert.
const dialog = ref<HTMLDialogElement | null>(null)
const titleId = useId()

watch(
  () => props.open,
  (open) => {
    if (!dialog.value) return
    if (open && !dialog.value.open) dialog.value.showModal()
    if (!open && dialog.value.open) dialog.value.close()
  },
  { flush: 'post' },
)

function onCancel(event: Event) {
  event.preventDefault()
  if (!props.busy) emit('cancel')
}

function onBackdrop(event: MouseEvent) {
  if (event.target === dialog.value && !props.busy) emit('cancel')
}
</script>

<template>
  <dialog
    ref="dialog"
    :aria-labelledby="titleId"
    class="m-auto w-[min(32rem,calc(100vw-2rem))] rounded-[var(--radius-card)] border-0 bg-surface p-0 text-ink shadow-[var(--shadow-pop)] backdrop:bg-[rgb(3_6_12/0.72)] backdrop:backdrop-blur-[2px] open:animate-rise-in"
    @cancel="onCancel"
    @click="onBackdrop"
  >
    <div class="p-5 sm:p-6">
      <div class="flex items-start justify-between gap-4">
        <h2 :id="titleId" class="text-lg font-semibold">{{ title }}</h2>
        <button
          type="button"
          class="-m-1 rounded-md p-1 text-ink-subtle hover:bg-raised hover:text-ink"
          aria-label="Close"
          :disabled="busy"
          @click="emit('cancel')"
        >
          <X class="size-4" aria-hidden="true" />
        </button>
      </div>
      <div class="mt-3 space-y-3 text-sm text-ink-muted">
        <slot />
      </div>
      <div class="mt-6 flex flex-col-reverse gap-2 sm:flex-row sm:justify-end">
        <AppButton variant="ghost" :disabled="busy" @click="emit('cancel')">Cancel</AppButton>
        <AppButton :variant="tone" :loading="busy" @click="emit('confirm')">{{ confirmLabel }}</AppButton>
      </div>
    </div>
  </dialog>
</template>
