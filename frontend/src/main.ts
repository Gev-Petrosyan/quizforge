import './styles/main.css'

import { createApp } from 'vue'

import { onUnauthorized } from './api/session'
import App from './App.vue'
import { useAuth } from './composables/useAuth'
import { useToast } from './composables/useToast'
import router from './router'

// The server rejected the session (expired or revoked): forget it and send the learner to sign in,
// coming back to the same page afterwards. Several requests can fail at once, so act only once.
onUnauthorized(() => {
  const current = router.currentRoute.value
  if (current.meta.guest) return
  useAuth().forget()
  useToast().info('Your session has ended. Please sign in again.')
  void router.replace({ name: 'login', query: { redirect: current.fullPath } })
})

createApp(App).use(router).mount('#app')
