# Kerala Return Loads

Pooling freight from several customers so trucks in Kerala carry loads both ways.

## What works today
| Part | Where | State |
| --- | --- | --- |
| Accounts (register, log in, profile) | `frontend/` (Nuxt 4) + `backend/` (Spring Boot, PostgreSQL) | Server side |
| Load-pooling planner demo | `/planner.html` | Runs in the browser; data stays on one device; not linked to accounts |
| Loads, trips, dispatcher API | [docs/planned-api.md](docs/planned-api.md) | Not in this repository |

## Run locally
Needs JDK 21, Maven 3.9, Docker and Node 24.

```bash
cd backend
docker compose up -d
export JWT_SECRET="$(openssl rand -base64 48)"
mvn spring-boot:run
```
In a second terminal:
```bash
cd frontend
npm ci
npm run dev
```
Open http://localhost:3000. API docs: http://localhost:8080/swagger-ui.html.

## Docs
- [Deployment](docs/DEPLOYMENT.md)
- [Versioning and commits](docs/CONTRIBUTING.md)
- [Design document](docs/design.docx)
- [Changelog](CHANGELOG.md)
