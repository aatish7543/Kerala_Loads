> **Planned API.** The loads, trips and dispatcher endpoints below are not in this repository. `backend/` currently has register, login and `/api/me` only.

# Kerala Return Loads: frontend API guide (Nuxt)

Backend: `http://localhost:8080`. Swagger: `/swagger-ui.html`.

The sample responses are written from the backend code, not captured from a running server. IDs, order of JSON keys and error wording may differ. Prices and trip figures come from the real pricing and matching code.

The curl commands are for **Git Bash or WSL** (in PowerShell, `curl` means something else).

```bash
B=http://localhost:8080/api
```

## Basics
- Send `Authorization: Bearer <token>` on everything except register and login. Tokens last 1 hour; there is no refresh.
- Roles: `CUSTOMER`, `DRIVER`, `DISPATCHER`. Using another role's URL gives 403.
- The backend has **no CORS setup**, so call it through Nuxt server routes (see the end).
- There is **no "current user" endpoint**. Login returns the role, but not the name.
- Money is whole rupees, weight is tonnes, distance is km, time is minutes.
- Some responses use camelCase and database rows use snake_case. Both are shown exactly as the code returns them.

## Errors
```json
{ "status": 409, "title": "Conflict", "detail": "Load not found or no longer open", "instance": "/api/customer/loads/1" }
```
| Status | Meaning |
| --- | --- |
| 400 | Invalid input (`detail` is often just "Invalid request content.") |
| 401 | Missing or expired token (empty body), or wrong login (JSON body) |
| 403 | Wrong role (empty body) |
| 404 | No truck, or unknown rate band |
| 409 | Duplicate username or phone, load already taken, stale suggestion, active trip exists |

## Auth
### Register: `POST /auth/register` → 201, empty body
```bash
curl -i $B/auth/register -H 'Content-Type: application/json' -d '{
  "username":"anu","password":"password123","name":"Anu Foods",
  "phone":"9000000001","homeTown":"EKM","role":"CUSTOMER"}'

curl -i $B/auth/register -H 'Content-Type: application/json' -d '{
  "username":"ravi","password":"password123","name":"Ravi",
  "phone":"9000000002","homeTown":"TVM","role":"DRIVER",
  "bodyType":"dry","capacityTonnes":10}'
```
Rules: username 3–50 (`A-Z a-z 0-9 . _ -`), password 8–72, phone 10–15 digits with optional `+`, capacity 0.5–40. `bodyType`: `dry`, `frozen`, `chilled`, `pharma`, `hazard`. Dispatchers cannot register; the account comes from environment variables.

### Login: `POST /auth/login`
```bash
curl $B/auth/login -H 'Content-Type: application/json' -d '{"username":"anu","password":"password123"}'
```
```json
{ "accessToken": "eyJhbGciOiJIUzI1NiJ9...", "tokenType": "Bearer", "expiresIn": 3600, "role": "CUSTOMER" }
```
Save the tokens for the commands below:
```bash
CUST=<anu token>; DRIVER=<ravi token>; ADMIN=<dispatch token>
```

## Lookups (any signed-in user)
### `GET /towns` (17 rows)
```bash
curl $B/towns -H "Authorization: Bearer $CUST"
```
```json
[ { "id": "ALP", "name": "Alappuzha", "lat": 9.5, "lon": 76.34 },
  { "id": "EKM", "name": "Ernakulam", "lat": 9.98, "lon": 76.28 } ]
```
### `GET /cargo-types` (15 rows)
```bash
curl $B/cargo-types -H "Authorization: Bearer $CUST"
```
```json
[ { "id": 1, "name": "Rice and grains", "body_type": "dry", "temperature": "Ambient", "rate_factor": 1.0, "food_flag": "F" },
  { "id": 3, "name": "Packaged food (FMCG)", "body_type": "dry", "temperature": "Ambient", "rate_factor": 1.0, "food_flag": "F" } ]
```
### `GET /quote`
```bash
curl "$B/quote?from=TVM&to=EKM&cargoTypeId=3&tonnes=5" -H "Authorization: Bearer $CUST"
```
```json
{ "km": 200, "bodyType": "dry", "temperature": "Ambient", "price": 5000 }
```

## Customer
### Post a load: `POST /customer/loads` → 201
`price` is optional (the quote is used). Weight 0.5–10.
```bash
curl $B/customer/loads -H "Authorization: Bearer $CUST" -H 'Content-Type: application/json' \
  -d '{"from":"TVM","to":"EKM","cargoTypeId":3,"tonnes":5}'
curl $B/customer/loads -H "Authorization: Bearer $CUST" -H 'Content-Type: application/json' \
  -d '{"from":"EKM","to":"TVM","cargoTypeId":1,"tonnes":6}'
```
```json
{ "id": 1 }
```
### My loads: `GET /customer/loads`
```bash
curl $B/customer/loads -H "Authorization: Bearer $CUST"
```
```json
[ { "id": 2, "customer_id": 2, "from_town_id": "EKM", "to_town_id": "TVM", "cargo_type_id": 1,
    "tonnes": 6.00, "price": 6000, "status": "OPEN", "driver_name": null, "shared_with": 0 } ]
```
`status`: `OPEN`, `ASSIGNED`, `DELIVERED`, `CANCELLED`. `shared_with` counts other customers on the trip.

### Reprice or cancel (open loads only) → 200, empty body
```bash
curl -i -X PATCH $B/customer/loads/1 -H "Authorization: Bearer $CUST" -H 'Content-Type: application/json' -d '{"price":5500}'
curl -i -X DELETE $B/customer/loads/1 -H "Authorization: Bearer $CUST"
```
The samples below assume you skip these two.

## Driver
### Suggested trip: `GET /driver/suggestion`
`destination` is optional; leave it out for the best trip.
```bash
curl "$B/driver/suggestion?destination=EKM" -H "Authorization: Bearer $DRIVER"
```
```json
{ "found": true,
  "trip": {
    "destination": "EKM",
    "out": { "path": ["TVM","EKM"], "km": 200, "minutes": 300.0, "net": -1700.0,
      "loads": [ { "id": 1, "from": "TVM", "to": "EKM", "tonnes": 5.0, "price": 5000, "body": "dry", "flag": "F" } ] },
    "back": { "path": ["EKM","TVM"], "km": 200, "minutes": 300.0, "net": -700.0,
      "loads": [ { "id": 2, "from": "EKM", "to": "TVM", "tonnes": 6.0, "price": 6000, "body": "dry", "flag": "F" } ] },
    "nights": 0, "profit": -2400.0 } }
```
Nothing suitable: `{ "found": false }`. `profit` can be negative, so show it as a loss.

### Accept: `POST /driver/trips` → 201
Send the load IDs exactly as suggested. On 409, fetch the suggestion again.
```bash
curl $B/driver/trips -H "Authorization: Bearer $DRIVER" -H 'Content-Type: application/json' \
  -d '{"destination":"EKM","outLoadIds":[1],"backLoadIds":[2]}'
```
```json
{ "tripId": 1 }
```
### My trips: `GET /driver/trips`
```bash
curl $B/driver/trips -H "Authorization: Bearer $DRIVER"
```
```json
[ { "id": 1, "driver_id": 3, "truck_id": 1, "destination_town_id": "EKM", "est_profit": -2400,
    "status": "GOING", "driver_name": "Ravi",
    "loads": [
      { "leg": "OUT", "id": 1, "from_town_id": "TVM", "to_town_id": "EKM", "tonnes": 5.00, "price": 5000,
        "status": "ASSIGNED", "cargo": "Packaged food (FMCG)", "customer": "Anu Foods" },
      { "leg": "BACK", "id": 2, "from_town_id": "EKM", "to_town_id": "TVM", "tonnes": 6.00, "price": 6000,
        "status": "ASSIGNED", "cargo": "Rice and grains", "customer": "Anu Foods" } ] } ]
```
### Deliver a leg → 200, empty body
`OUT` while status is `GOING`, then `BACK` while `RETURNING`; after that it is `COMPLETED`.
```bash
curl -i $B/driver/trips/1/deliver -H "Authorization: Bearer $DRIVER" -H 'Content-Type: application/json' -d '{"leg":"OUT"}'
```

## Dispatcher
```bash
curl $B/auth/login -H 'Content-Type: application/json' -d '{"username":"dispatch","password":"<your DISPATCHER_PASSWORD>"}'
```
### `GET /dispatcher/loads`
Same fields as "My loads", without `driver_name` and `shared_with`.
```bash
curl $B/dispatcher/loads -H "Authorization: Bearer $ADMIN"
```
### `GET /dispatcher/trips`
Same shape as "My trips", for all drivers.
```bash
curl $B/dispatcher/trips -H "Authorization: Bearer $ADMIN"
```
### Club all loads: `POST /dispatcher/club`
Only assigns profitable trips.
```bash
curl -X POST $B/dispatcher/club -H "Authorization: Bearer $ADMIN"
```
```json
{ "tripsCreated": 0 }
```
### Set a rate: `PUT /dispatcher/rates/{small|medium|large}` → 200, empty body
small is up to 3 t, medium up to 9 t, large above that. There is no endpoint to read current rates. Defaults (rate per tonne-km, minimum): 8 / 1200, 5 / 2500, 3.5 / 5000.
```bash
curl -i -X PUT $B/dispatcher/rates/medium -H "Authorization: Bearer $ADMIN" -H 'Content-Type: application/json' \
  -d '{"ratePerTkm":5.5,"minimum":2500}'
```

## Nuxt setup
The token stays in an httpOnly cookie, and the browser only talks to Nuxt. Run Spring Boot on 8080 and Nuxt on 3000.

`nuxt.config.ts`
```ts
export default defineNuxtConfig({
  runtimeConfig: { backendUrl: 'http://localhost:8080' } // override: NUXT_BACKEND_URL
})
```
`server/api/auth/login.post.ts`
```ts
export default defineEventHandler(async (event) => {
  const { backendUrl } = useRuntimeConfig(event)
  const body = await readBody(event)
  try {
    const t = await $fetch<{ accessToken: string, expiresIn: number, role: string }>(
      '/api/auth/login', { baseURL: backendUrl, method: 'POST', body })
    const opts = { sameSite: 'strict' as const, secure: !import.meta.dev, path: '/', maxAge: t.expiresIn }
    setCookie(event, 'access_token', t.accessToken, { ...opts, httpOnly: true })
    setCookie(event, 'role', t.role, opts) // for the UI only; the backend enforces roles
    return { role: t.role }
  } catch (e: any) {
    throw createError({ statusCode: e?.response?.status ?? 502, data: { message: e?.data?.detail ?? 'Login failed' } })
  }
})
```
`server/api/auth/logout.post.ts`
```ts
export default defineEventHandler((event) => {
  deleteCookie(event, 'access_token', { path: '/' })
  deleteCookie(event, 'role', { path: '/' })
  return { ok: true }
})
```
`server/api/backend/[...path].ts` forwards everything else (including register):
```ts
export default defineEventHandler((event) => {
  const { backendUrl } = useRuntimeConfig(event)
  const token = getCookie(event, 'access_token')
  const url = `${backendUrl}/api/${getRouterParam(event, 'path')}${getRequestURL(event).search}`
  return proxyRequest(event, url, { headers: token ? { authorization: `Bearer ${token}` } : {} })
})
```
`app/composables/useApi.ts`
```ts
export function useApi() {
  const request = useRequestFetch() // forwards cookies during SSR
  return <T>(path: string, opts: Parameters<typeof $fetch>[1] = {}) =>
    request<T>(`/api/backend${path}`, opts as any)
}
```
`app/middleware/auth.ts`
```ts
export default defineNuxtRouteMiddleware(() => {
  if (!useCookie('role').value) return navigateTo('/login')
})
```
In a page:
```ts
definePageMeta({ middleware: 'auth' })
const api = useApi()
const { data: loads, refresh } = await useAsyncData('my-loads', () => api<any[]>('/customer/loads'))

async function cancel(id: number) {
  await api(`/customer/loads/${id}`, { method: 'DELETE' })
  await refresh()
}
// login: await $fetch('/api/auth/login', { method: 'POST', body: { username, password } })
```
On a 401 from the proxy, call logout and send the user to `/login`.
