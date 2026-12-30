export default defineNuxtRouteMiddleware(async (to) => {
  const { user, fetchUser } = useAuth()
  await fetchUser()
  if (!user.value) return navigateTo('/login')
  // Each role has one home page. The backend enforces roles; this only picks the screen.
  const home = `/${user.value.roles[0]?.replace('ROLE_', '').toLowerCase()}`
  if (to.path !== home) return navigateTo(home)
})
