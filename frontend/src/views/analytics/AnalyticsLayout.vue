<script setup lang="ts">
import { useRoute } from 'vue-router'

import PageHeader from '@/components/ui/PageHeader.vue'

const route = useRoute()
const TABS = [
  { name: 'analytics-progress', label: 'Progress' },
  { name: 'analytics-history', label: 'History' },
  { name: 'analytics-algorithm', label: 'Algorithm' },
]
</script>

<template>
  <PageHeader
    eyebrow="Learning analytics"
    title="How your learning adapts"
    description="Mastery and trends per topic, every past attempt, and the parameters that drive difficulty."
  />
  <nav class="mb-6 overflow-x-auto" aria-label="Analytics sections">
    <ul class="inline-flex gap-1 rounded-[var(--radius-control)] border border-line bg-surface p-1" role="list">
      <li v-for="tab in TABS" :key="tab.name">
        <RouterLink
          :to="{ name: tab.name }"
          class="flex h-8 items-center rounded-[7px] px-3.5 text-sm font-medium transition-colors"
          :class="route.name === tab.name ? 'bg-raised text-ink shadow-sm' : 'text-ink-muted hover:text-ink'"
          :aria-current="route.name === tab.name ? 'page' : undefined"
        >
          {{ tab.label }}
        </RouterLink>
      </li>
    </ul>
  </nav>
  <RouterView />
</template>
