<script setup lang="ts">
import { useRoute } from 'vue-router'

import AppShell from '@/components/layout/AppShell.vue'
import ToastHost from '@/components/ui/ToastHost.vue'

const route = useRoute()
</script>

<template>
  <!-- Nothing matches until the first navigation (and its sign-in check) resolves; the catch-all matches after. -->
  <template v-if="route.matched.length">
    <RouterView v-if="route.meta.focus || route.meta.guest" />
    <AppShell v-else>
      <RouterView />
    </AppShell>
  </template>
  <ToastHost />
</template>
