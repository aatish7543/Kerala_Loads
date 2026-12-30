// Forwards /api/backend/* to Spring Boot, adding the token from the httpOnly cookie.
export default defineEventHandler((event) => {
  const path = getRouterParam(event, 'path') ?? ''
  // Login must go through /api/auth/login so page scripts never see the token.
  if (path.startsWith('auth/login') || path.split('/').includes('..')) {
    throw createError({ statusCode: 404 })
  }
  const { backendUrl } = useRuntimeConfig(event)
  // Public auth calls get no token, so a stale cookie cannot make sign-up fail.
  const token = path.startsWith('auth/') ? undefined : getCookie(event, TOKEN_COOKIE)
  const url = `${backendUrl.replace(/\/$/, '')}/api/${path}${getRequestURL(event).search}`
  return proxyRequest(event, url, {
    headers: { cookie: '', authorization: token ? `Bearer ${token}` : '' }
  })
})
