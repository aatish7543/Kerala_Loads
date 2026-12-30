# Kerala Return Loads

Pooling freight from several customers so trucks in Kerala carry loads both ways.

## What works
| Part | Where |
| --- | --- |
| Accounts with customer, truck driver and dispatcher roles | `frontend/` (Nuxt 4) + `backend/` (Spring Boot, PostgreSQL) |
| Customers post, reprice and cancel loads | `/customer` |
| Drivers get suggested round trips, accept and deliver them | `/driver` |
| Dispatcher sees all loads and trips, clubs loads, sets rates | `/dispatcher` |
| Offline planner demo (not linked to accounts) | `/planner.html` |

API guide: [docs/api.md](docs/api.md).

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
