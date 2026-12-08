<script setup lang="ts">
import type { Component } from 'vue'

defineProps<{ icon: Component; title: string; description?: string }>()
</script>

<template>
  <div class="flex flex-col items-center justify-center px-4 py-10 text-center">
    <div class="mb-4 grid size-11 place-items-center rounded-xl border border-line bg-raised text-ink-muted">
      <component :is="icon" class="size-5" aria-hidden="true" />
    </div>
    <p class="font-medium text-ink">{{ title }}</p>
    <p v-if="description" class="mt-1 max-w-sm text-sm text-ink-muted">{{ description }}</p>
    <div v-if="$slots.default" class="mt-5 flex flex-wrap justify-center gap-2">
      <slot />
    </div>
  </div>
</template>
