# Deploying to Vercel

One project with two services (`vercel.json`). The Nuxt frontend is public. The Spring Boot backend is private and reachable only through the service binding, which sets `NUXT_BACKEND_URL`.

Vercel's container runtime is in beta: https://vercel.com/kb/guide/docker

## 1. Database
Create a PostgreSQL database (for example Neon, from the Vercel Marketplace). Use its **direct** (not pooled) connection details.

## 2. Import
Vercel > Add New > Project > import this GitHub repository. Leave Root Directory as the repository root.

## 3. Environment variables
| Name | Value |
| --- | --- |
| `DB_URL` | `jdbc:postgresql://HOST/DBNAME?sslmode=require` |
| `DB_USERNAME` | database user |
| `DB_PASSWORD` | database password |
| `JWT_SECRET` | output of `openssl rand -base64 48` |
| `DISPATCHER_PASSWORD` | at least 8 characters; creates the `dispatch` account on first start |

Do not set `PORT` or `NUXT_BACKEND_URL`. Use a separate database for Preview deployments.

## 4. Deploy and check
Deploy, then register and log in on the site. Every push to `main` redeploys.

## Limits
- The backend stops when idle, so the first request afterwards is slow while Java starts.
- There is no login rate limiting or token revocation yet. Add them before real users.
