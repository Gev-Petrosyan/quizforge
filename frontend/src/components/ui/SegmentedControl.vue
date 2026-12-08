<script setup lang="ts" generic="T extends string">
import { useId } from 'vue'

defineProps<{ options: { value: T; label: string; hint?: string }[]; label: string }>()
const model = defineModel<T>({ required: true })
const name = useId()
</script>

<template>
  <fieldset class="min-w-0">
    <legend class="sr-only">{{ label }}</legend>
    <div class="grid auto-cols-fr grid-flow-col gap-1 rounded-[var(--radius-control)] border border-line bg-canvas p-1">
      <label
        v-for="option in options"
        :key="option.value"
        class="relative flex min-h-9 cursor-pointer flex-col items-center justify-center rounded-[7px] px-2 py-1.5 text-center text-sm transition-colors has-[:focus-visible]:outline-2 has-[:focus-visible]:outline-offset-1 has-[:focus-visible]:outline-accent"
        :class="model === option.value ? 'bg-raised text-ink shadow-sm' : 'text-ink-muted hover:text-ink'"
      >
        <input v-model="model" type="radio" class="sr-only" :name="name" :value="option.value" />
        <span class="font-medium">{{ option.label }}</span>
        <span v-if="option.hint" class="text-[11px] leading-tight text-accent">{{ option.hint }}</span>
      </label>
    </div>
  </fieldset>
</template>
