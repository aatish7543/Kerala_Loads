export default defineEventHandler(async (event) => {
  const body = await readBody(event)
  await callBackend(event, '/api/auth/register', { method: 'POST', body })
  setResponseStatus(event, 201)
  return { ok: true }
})
