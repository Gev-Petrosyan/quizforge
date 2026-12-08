<script setup lang="ts">
import type { Component } from 'vue'

defineProps<{ label: string; value: string; hint?: string; icon: Component }>()
</script>

<template>
  <div class="card flex min-w-0 flex-col gap-3 p-4 sm:p-5">
    <div class="flex items-center justify-between gap-2">
      <span class="truncate text-[13px] text-ink-muted">{{ label }}</span>
      <component :is="icon" class="size-4 shrink-0 text-ink-subtle" aria-hidden="true" />
    </div>
    <div>
      <p class="font-mono text-[26px] leading-none font-medium tracking-tight text-ink tabular-nums">{{ value }}</p>
      <p v-if="hint" class="mt-2 truncate text-xs text-ink-subtle">{{ hint }}</p>
    </div>
  </div>
</template>
