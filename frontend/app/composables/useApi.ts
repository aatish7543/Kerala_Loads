export async function api<T = any>(path: string, opts: any = {}): Promise<T> {
  try {
    return await $fetch<T>(`/api/backend${path}`, opts) as T
  } catch (e: any) {
    if (e?.response?.status === 401) {
      await useAuth().logout()
      await navigateTo('/login')
    }
    throw e
  }
}

export const errorText = (e: any, fallback: string) =>
  e?.data?.data?.message ?? e?.data?.detail ?? fallback

/** Runs an action, keeping its busy state and message for the page. */
export function useAction() {
  const busy = ref(false), message = ref(''), failed = ref(false)
  async function run(fn: () => Promise<unknown>, done = '') {
    busy.value = true; message.value = ''; failed.value = false
    try { await fn(); message.value = done }
    catch (e: any) { failed.value = true; message.value = errorText(e, 'That did not work. Try again.') }
    finally { busy.value = false }
  }
  return { busy, message, failed, run }
}

export async function useTowns() {
  const { data } = await useAsyncData('towns', () => api<any[]>('/towns'))
  const town = (id: string) => data.value?.find(t => t.id === id)?.name ?? id
  return { towns: data, town }
}
