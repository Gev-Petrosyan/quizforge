import { createRouter, createWebHistory } from 'vue-router'

import { sessionToken } from '@/api/session'
import { safeRedirect } from '@/lib/redirect'
import DashboardView from '@/views/DashboardView.vue'

declare module 'vue-router' {
  interface RouteMeta {
    title?: string
    /** Focus mode hides the app navigation (used while taking a quiz). */
    focus?: boolean
    /** Sign-in pages: open without a session, rendered without the app shell, skipped once signed in. */
    guest?: boolean
  }
}

const router = createRouter({
  history: createWebHistory(import.meta.env.BASE_URL),
  routes: [
    {
      path: '/login',
      name: 'login',
      component: () => import('@/views/auth/LoginView.vue'),
      meta: { title: 'Sign in', guest: true },
    },
    {
      path: '/register',
      name: 'register',
      component: () => import('@/views/auth/RegisterView.vue'),
      meta: { title: 'Create account', guest: true },
    },
    { path: '/', name: 'dashboard', component: DashboardView, meta: { title: 'Dashboard' } },
    {
      path: '/create',
      name: 'factory',
      component: () => import('@/views/QuizFactoryView.vue'),
      meta: { title: 'Quiz Factory' },
    },
    {
      path: '/attempts/:id(\\d+)',
      name: 'player',
      component: () => import('@/views/QuizPlayerView.vue'),
      props: (route) => ({ id: Number(route.params.id) }),
      meta: { title: 'Quiz', focus: true },
    },
    {
      path: '/attempts/:id(\\d+)/results',
      name: 'results',
      component: () => import('@/views/ResultsView.vue'),
      props: (route) => ({ id: Number(route.params.id) }),
      meta: { title: 'Results' },
    },
    {
      path: '/analytics',
      component: () => import('@/views/analytics/AnalyticsLayout.vue'),
      children: [
        {
          path: '',
          name: 'analytics-progress',
          component: () => import('@/views/analytics/ProgressView.vue'),
          meta: { title: 'Progress' },
        },
        {
          path: 'history',
          name: 'analytics-history',
          component: () => import('@/views/analytics/HistoryView.vue'),
          meta: { title: 'History' },
        },
        {
          path: 'algorithm',
          name: 'analytics-algorithm',
          component: () => import('@/views/analytics/AlgorithmView.vue'),
          meta: { title: 'Algorithm' },
        },
      ],
    },
    {
      path: '/:pathMatch(.*)*',
      name: 'not-found',
      component: () => import('@/views/NotFoundView.vue'),
      meta: { title: 'Not found' },
    },
  ],
  scrollBehavior: (_to, _from, saved) => saved ?? { top: 0 },
})

/** Every page except the sign-in pages needs a session; the server still checks every request. */
router.beforeEach((to) => {
  const signedIn = sessionToken() !== null
  if (to.meta.guest) {
    return signedIn ? safeRedirect(to.query.redirect) : true
  }
  if (!signedIn) {
    return { name: 'login', query: to.fullPath === '/' ? {} : { redirect: to.fullPath } }
  }
  return true
})

router.afterEach((to) => {
  document.title = to.meta.title ? `${to.meta.title} · QuizForge` : 'QuizForge'
})

export default router
