import { readonly, ref } from 'vue'

export type ToastTone = 'success' | 'error' | 'info'

export interface Toast {
  id: number
  tone: ToastTone
  message: string
}

const TOAST_LIFETIME_MS = 4500
const toasts = ref<Toast[]>([])
let nextId = 1

function dismiss(id: number) {
  toasts.value = toasts.value.filter((toast) => toast.id !== id)
}

function show(message: string, tone: ToastTone = 'info') {
  const id = nextId++
  toasts.value = [...toasts.value, { id, tone, message }]
  setTimeout(() => dismiss(id), TOAST_LIFETIME_MS)
}

export function useToast() {
  return {
    toasts: readonly(toasts),
    dismiss,
    success: (message: string) => show(message, 'success'),
    error: (message: string) => show(message, 'error'),
    info: (message: string) => show(message, 'info'),
  }
}
