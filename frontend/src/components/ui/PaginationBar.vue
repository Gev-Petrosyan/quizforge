<script setup lang="ts">
import { ChevronLeft, ChevronRight } from '@lucide/vue'

import AppButton from './AppButton.vue'

defineProps<{ page: number; totalPages: number; totalElements: number; disabled?: boolean }>()
const emit = defineEmits<{ change: [page: number] }>()
</script>

<template>
  <nav
    v-if="totalPages > 1"
    class="flex items-center justify-between gap-3 border-t border-line-soft px-5 py-3 sm:px-6"
    aria-label="Pagination"
  >
    <p class="text-[13px] text-ink-subtle">
      Page <span class="text-ink tabular-nums">{{ page + 1 }}</span> of <span class="tabular-nums">{{ totalPages }}</span>
      <span class="hidden sm:inline"> · {{ totalElements }} total</span>
    </p>
    <div class="flex gap-2">
      <AppButton size="sm" :disabled="disabled || page === 0" aria-label="Previous page" @click="emit('change', page - 1)">
        <ChevronLeft class="size-4" aria-hidden="true" /> <span class="hidden sm:inline">Previous</span>
      </AppButton>
      <AppButton size="sm" :disabled="disabled || page >= totalPages - 1" aria-label="Next page" @click="emit('change', page + 1)">
        <span class="hidden sm:inline">Next</span> <ChevronRight class="size-4" aria-hidden="true" />
      </AppButton>
    </div>
  </nav>
</template>
