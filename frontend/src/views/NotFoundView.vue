<script setup lang="ts">
import { Compass } from '@lucide/vue'

import AppButton from '@/components/ui/AppButton.vue'
import EmptyState from '@/components/ui/EmptyState.vue'
</script>

<template>
  <div class="card mt-10">
    <EmptyState :icon="Compass" title="Page not found" description="The page you were looking for does not exist or has moved.">
      <AppButton variant="primary" :to="{ name: 'dashboard' }">Back to dashboard</AppButton>
    </EmptyState>
  </div>
</template>
