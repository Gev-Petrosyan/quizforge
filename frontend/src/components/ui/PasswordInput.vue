<script setup lang="ts">
import { Eye, EyeOff } from '@lucide/vue'
import { ref } from 'vue'

defineProps<{
  id: string
  autocomplete: 'current-password' | 'new-password'
  invalid?: boolean
  describedby?: string
}>()

const model = defineModel<string>({ required: true })
const visible = ref(false)
</script>

<template>
  <div class="relative">
    <input
      :id="id"
      v-model="model"
      :type="visible ? 'text' : 'password'"
      class="field pr-11"
      :autocomplete="autocomplete"
      autocapitalize="off"
      spellcheck="false"
      :aria-invalid="invalid || undefined"
      :aria-describedby="describedby"
    />
    <button
      type="button"
      class="absolute inset-y-0 right-0 grid w-10 place-items-center rounded-r-[var(--radius-control)] text-ink-subtle hover:text-ink focus-visible:text-ink focus-visible:outline-2 focus-visible:outline-accent"
      :aria-label="visible ? 'Hide password' : 'Show password'"
      :aria-pressed="visible"
      :aria-controls="id"
      @click="visible = !visible"
    >
      <EyeOff v-if="visible" class="size-4" aria-hidden="true" />
      <Eye v-else class="size-4" aria-hidden="true" />
    </button>
  </div>
</template>
