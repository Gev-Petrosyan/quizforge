<script setup lang="ts">
withDefaults(defineProps<{ title?: string; description?: string; padded?: boolean; as?: string }>(), {
  title: undefined,
  description: undefined,
  padded: true,
  as: 'section',
})
</script>

<template>
  <component :is="as" class="card min-w-0" :class="padded ? 'p-5 sm:p-6' : ''">
    <header
      v-if="title || $slots.actions"
      class="mb-4 flex flex-wrap items-start justify-between gap-x-4 gap-y-2"
      :class="padded ? '' : 'px-5 pt-5 sm:px-6 sm:pt-6'"
    >
      <div class="min-w-0">
        <h2 v-if="title" class="text-[15px] font-semibold text-ink">{{ title }}</h2>
        <p v-if="description" class="mt-0.5 text-[13px] text-ink-muted">{{ description }}</p>
      </div>
      <div v-if="$slots.actions" class="flex shrink-0 items-center gap-2">
        <slot name="actions" />
      </div>
    </header>
    <slot />
  </component>
</template>
