export default defineEventHandler(async (event) => {
  const token = getCookie(event, TOKEN_COOKIE)
  if (!token) {
    throw createError({ statusCode: 401, data: { message: 'Not logged in' } })
  }
  try {
    return await callBackend<{ username: string, roles: string[] }>(event, '/api/me', {
      headers: { Authorization: `Bearer ${token}` }
    })
  } catch (error: any) {
    if (error.statusCode === 401) deleteCookie(event, TOKEN_COOKIE, { path: '/' })
    throw error
  }
})
