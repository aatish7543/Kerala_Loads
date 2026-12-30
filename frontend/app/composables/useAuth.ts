export interface CurrentUser {
  username: string
  roles: string[]
}

export function useAuth() {
  const user = useState<CurrentUser | null>('user', () => null)
  // Forwards the browser's cookie during server side rendering.
  const requestFetch = useRequestFetch()

  async function fetchUser() {
    try {
      user.value = await requestFetch<CurrentUser>('/api/me')
    } catch {
      user.value = null
    }
  }

  async function login(username: string, password: string) {
    await $fetch('/api/auth/login', { method: 'POST', body: { username, password } })
    await fetchUser()
  }

  // Registration goes through the proxy; no token is involved.
  async function register(details: Record<string, unknown>) {
    await $fetch('/api/backend/auth/register', { method: 'POST', body: details })
  }

  async function logout() {
    await $fetch('/api/auth/logout', { method: 'POST' })
    user.value = null
    // Drop cached page data so the next person to log in never sees it.
    clearNuxtData()
  }

  return { user, fetchUser, login, register, logout }
}
