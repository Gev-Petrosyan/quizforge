import { ref, shallowRef, type Ref, type ShallowRef } from 'vue'

import { toApiError, type ApiError } from '@/api/client'

export interface Resource<T> {
  data: ShallowRef<T | null>
  error: ShallowRef<ApiError | null>
  loading: Ref<boolean>
  reload: () => Promise<void>
}

/**
 * Loading / error / data state for one request. A newer reload supersedes an older one,
 * so a slow response can never overwrite fresher data.
 */
export function useResource<T>(loader: () => Promise<T>, options: { immediate?: boolean } = {}): Resource<T> {
  const data = shallowRef<T | null>(null)
  const error = shallowRef<ApiError | null>(null)
  const loading = ref(false)
  let generation = 0

  async function reload() {
    const current = ++generation
    loading.value = true
    error.value = null
    try {
      const result = await loader()
      if (current === generation) data.value = result
    } catch (cause) {
      if (current === generation) error.value = toApiError(cause)
    } finally {
      if (current === generation) loading.value = false
    }
  }

  if (options.immediate ?? true) void reload()
  return { data, error, loading, reload }
}
