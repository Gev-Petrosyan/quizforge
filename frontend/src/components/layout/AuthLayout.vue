<script setup lang="ts">
import BrandMark from './BrandMark.vue'

defineProps<{
  title: string
  subtitle: string
}>()
</script>

<template>
  <main id="main" class="grid min-h-dvh place-items-center px-4 py-10">
    <div class="w-full max-w-[400px] animate-rise-in">
      <div class="mb-8 flex justify-center">
        <BrandMark />
      </div>
      <section class="card p-6 sm:p-8" aria-labelledby="auth-title">
        <h1 id="auth-title" class="text-xl font-semibold tracking-tight text-ink">{{ title }}</h1>
        <p class="mt-1.5 text-sm text-ink-muted">{{ subtitle }}</p>
        <div class="mt-6">
          <slot />
        </div>
      </section>
      <p class="mt-6 text-center text-sm text-ink-muted">
        <slot name="footer" />
      </p>
    </div>
  </main>
</template>
