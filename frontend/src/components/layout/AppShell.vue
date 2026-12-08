<script setup lang="ts">
import { ChartNoAxesCombined, LayoutDashboard, LogOut, Sparkles } from '@lucide/vue'
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'

import { useAuth } from '@/composables/useAuth'
import { useProfile } from '@/composables/useProfile'
import BrandMark from './BrandMark.vue'

const route = useRoute()
const router = useRouter()
const { profile, load } = useProfile()
const { logout } = useAuth()
onMounted(() => void load().catch(() => undefined))

const signingOut = ref(false)
async function signOut() {
  signingOut.value = true
  try {
    await logout()
    await router.replace({ name: 'login' })
  } finally {
    signingOut.value = false
  }
}

const NAV = [
  { to: { name: 'dashboard' }, label: 'Dashboard', icon: LayoutDashboard, match: ['dashboard'] },
  { to: { name: 'factory' }, label: 'Quiz Factory', icon: Sparkles, match: ['factory', 'player', 'results'] },
  {
    to: { name: 'analytics-progress' },
    label: 'Analytics',
    icon: ChartNoAxesCombined,
    match: ['analytics-progress', 'analytics-history', 'analytics-algorithm'],
  },
]

const activeName = computed(() => String(route.name ?? ''))
const initials = computed(() =>
  (profile.value?.displayName ?? '')
    .split(/\s+/)
    .map((part) => part[0])
    .join('')
    .slice(0, 2)
    .toUpperCase(),
)
</script>

<template>
  <div class="min-h-dvh lg:grid lg:grid-cols-[248px_minmax(0,1fr)]">
    <a
      href="#main"
      class="sr-only z-50 rounded-md bg-accent px-3 py-2 font-medium text-accent-ink focus:not-sr-only focus:fixed focus:top-3 focus:left-3"
    >
      Skip to content
    </a>

    <!-- Desktop sidebar -->
    <aside class="sticky top-0 hidden h-dvh flex-col border-r border-line-soft bg-surface/60 px-4 py-5 lg:flex">
      <RouterLink :to="{ name: 'dashboard' }" class="flex items-center gap-2.5 rounded-lg px-2 py-1" aria-label="QuizForge home">
        <BrandMark />
      </RouterLink>
      <nav class="mt-8 flex flex-col gap-1" aria-label="Main">
        <RouterLink
          v-for="item in NAV"
          :key="item.label"
          :to="item.to"
          class="flex h-10 items-center gap-3 rounded-[var(--radius-control)] px-3 text-sm font-medium transition-colors"
          :class="item.match.includes(activeName) ? 'bg-raised text-ink' : 'text-ink-muted hover:bg-raised/60 hover:text-ink'"
          :aria-current="item.match.includes(activeName) ? 'page' : undefined"
        >
          <component
            :is="item.icon"
            class="size-[18px]"
            :class="item.match.includes(activeName) ? 'text-accent' : ''"
            aria-hidden="true"
          />
          {{ item.label }}
        </RouterLink>
      </nav>
      <div v-if="profile" class="mt-auto flex items-center gap-3 rounded-xl border border-line-soft bg-canvas/60 p-3">
        <span class="grid size-8 place-items-center rounded-full bg-accent-soft text-xs font-semibold text-accent">
          {{ initials }}
        </span>
        <div class="min-w-0 flex-1">
          <p class="truncate text-sm font-medium text-ink">{{ profile.displayName }}</p>
          <p class="truncate text-xs text-ink-subtle">{{ profile.username ? `@${profile.username}` : 'Signed in' }}</p>
        </div>
        <button
          type="button"
          class="grid size-8 shrink-0 place-items-center rounded-[var(--radius-control)] text-ink-subtle transition-colors hover:bg-raised hover:text-ink disabled:opacity-50"
          aria-label="Sign out"
          title="Sign out"
          :disabled="signingOut"
          @click="signOut"
        >
          <LogOut class="size-4" aria-hidden="true" />
        </button>
      </div>
    </aside>

    <!-- Mobile top bar -->
    <header
      class="sticky top-0 z-30 flex h-14 items-center justify-between border-b border-line-soft bg-canvas/85 px-4 backdrop-blur lg:hidden"
    >
      <RouterLink :to="{ name: 'dashboard' }" aria-label="QuizForge home"><BrandMark /></RouterLink>
      <div class="flex items-center gap-1">
        <span v-if="profile" class="grid size-8 place-items-center rounded-full bg-accent-soft text-xs font-semibold text-accent" :title="profile.displayName">
          {{ initials }}
        </span>
        <button
          type="button"
          class="grid size-10 place-items-center rounded-[var(--radius-control)] text-ink-subtle hover:bg-raised hover:text-ink disabled:opacity-50"
          aria-label="Sign out"
          :disabled="signingOut"
          @click="signOut"
        >
          <LogOut class="size-[18px]" aria-hidden="true" />
        </button>
      </div>
    </header>

    <main id="main" class="min-w-0 px-4 pt-6 pb-28 sm:px-6 lg:px-10 lg:pt-10 lg:pb-16">
      <div class="mx-auto w-full max-w-[1180px]">
        <slot />
      </div>
    </main>

    <!-- Mobile bottom navigation -->
    <nav
      class="fixed inset-x-0 bottom-0 z-30 grid grid-cols-3 border-t border-line-soft bg-surface/95 pb-[env(safe-area-inset-bottom)] backdrop-blur lg:hidden"
      aria-label="Main"
    >
      <RouterLink
        v-for="item in NAV"
        :key="item.label"
        :to="item.to"
        class="flex h-16 flex-col items-center justify-center gap-1 text-[11px] font-medium"
        :class="item.match.includes(activeName) ? 'text-accent' : 'text-ink-muted'"
        :aria-current="item.match.includes(activeName) ? 'page' : undefined"
      >
        <component :is="item.icon" class="size-5" aria-hidden="true" />
        {{ item.label }}
      </RouterLink>
    </nav>
  </div>
</template>
