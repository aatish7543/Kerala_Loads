import type { H3Event } from 'h3'

export const TOKEN_COOKIE = 'access_token'

// Calls Spring Boot and passes its error status and message on to the browser.
export async function callBackend<T>(
  event: H3Event,
  path: string,
  options: { method?: 'GET' | 'POST', body?: Record<string, unknown>, headers?: Record<string, string> } = {}
): Promise<T> {
  const { backendUrl } = useRuntimeConfig(event)
  try {
    return await $fetch<T>(path, { baseURL: backendUrl, ...options }) as T
  } catch (error: any) {
    const status: number = error?.response?.status ?? 502
    const message: string = error?.data?.detail
      ?? (status === 502 ? 'Backend is not reachable' : 'Request failed')
    throw createError({ statusCode: status, data: { message } })
  }
}
