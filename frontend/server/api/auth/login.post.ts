interface TokenResponse {
  accessToken: string
  expiresIn: number
}

export default defineEventHandler(async (event) => {
  const body = await readBody(event)
  const token = await callBackend<TokenResponse>(event, '/api/auth/login', { method: 'POST', body })

  // httpOnly keeps the token out of reach of page scripts.
  setCookie(event, TOKEN_COOKIE, token.accessToken, {
    httpOnly: true,
    sameSite: 'strict',
    secure: !import.meta.dev,
    path: '/',
    maxAge: token.expiresIn
  })
  return { ok: true }
})
