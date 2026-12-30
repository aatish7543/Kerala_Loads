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

  async function register(username: string, password: string, role: string) {
    await $fetch('/api/auth/register', { method: 'POST', body: { username, password, role } })
  }

  async function logout() {
    await $fetch('/api/auth/logout', { method: 'POST' })
    user.value = null
  }

  return { user, fetchUser, login, register, logout }
}
