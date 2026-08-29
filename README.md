# Arivoli Ecommerce Service

Ecommerce domain service (product catalog, admin APIs) for Arivoli products such as Sri Raja Super Mart.

| | |
|---|---|
| **Port** | `8084` |
| **Context path** | `/api/ecommerce` |
| **Health** | `GET /api/ecommerce/actuator/health` |
| **Swagger (h2/local)** | `http://localhost:8084/api/ecommerce/swagger-ui.html` |

MySQL is **not** used. PostgreSQL + H2 only.

## Purpose

- Product catalog (categories, products, images)
- Admin product CRUD at `/v1/admin/products`
- Storefront listing at `/v1/products` (ACTIVE products only)

Orchestration exposes these to the UI as:

| Layer | Admin | Storefront |
|-------|-------|------------|
| UI | `/app-api/admin/ecommerce/v1/products` | `/app-api/ecommerce/v1/products` |
| Orchestration | `/admin/ecommerce/v1/products` | `/ecommerce/v1/products` |
| This service | `/api/ecommerce/v1/admin/products` | `/api/ecommerce/v1/products` |

## Tech stack

- Java 21, Spring Boot 3.4
- PostgreSQL + Flyway (H2 in-memory default)
- Maan frameworks (core, web, data, security)

---

## Local development

### Prerequisites

- Java 21
- Optional: Docker (shared PostgreSQL)
- JWT from auth (for admin APIs) — same `JWT_SECRET` as auth/user/orchestration

### Profiles

| Profile | Database | When to use |
|---------|----------|-------------|
| **`local`** (default) | PostgreSQL on `localhost:5432` | Default `bootRun` — full stack / admin work |
| **`h2`** | In-memory H2 (PostgreSQL mode) | Smoke tests, no DB — `SPRING_PROFILES_ACTIVE=h2` |
| **`docker`** | PostgreSQL in Docker | Container runs |
| **`gcp`** | Cloud SQL PostgreSQL | Cloud Run |

### Option A — PostgreSQL (default)

**1. Start shared Postgres:**

```bash
cd ../arivoli-orchestration-service
docker compose -f docker-compose.postgres.yml up -d
```

**2. Configure env** (one time):

```bash
cp env/env.local.example env/env.local.dev
# Adjust DB_PASSWORD / JWT_SECRET if needed
```

**3. Run:**

```bash
./gradlew bootRun
```

Flyway creates schema and seed categories on first connect.

Verify:

```bash
curl http://localhost:8084/api/ecommerce/v1/ping
curl http://localhost:8084/api/ecommerce/actuator/health
curl http://localhost:8084/api/ecommerce/v1/products
```

### Option B — H2 (no database)

```bash
# PowerShell
$env:SPRING_PROFILES_ACTIVE="h2"
./gradlew bootRun
```

### Full local stack startup order

| Step | Service | Port |
|------|---------|------|
| 1 | PostgreSQL | 5432 |
| 2 | Auth | 8082 |
| 3 | User | 8083 |
| 4 | **Ecommerce** (this) | 8084 |
| 5 | Orchestration | 8500 — set `ECOMMERCE_SERVICE_URL=http://localhost:8084` |
| 6 | UI | 5173 — Vite proxies `/app-api` → orchestration |

Admin APIs require JWT with `ECOMMERCE_PRODUCT_ADMIN_*` permissions (seeded for SUPER_ADMIN/ADMIN in auth DB).

---

## Environment configuration

| Variable | Description | Default |
|----------|-------------|---------|
| `SPRING_PROFILES_ACTIVE` | Active profile | `local` |
| `PORT` | Server port | `8084` |
| `DB_HOST` / `DB_PORT` / `DB_NAME` | PostgreSQL | `localhost:5432` / `arivoli_ecommerce_db` |
| `DB_USERNAME` / `DB_PASSWORD` | DB credentials | `postgres` / per env |
| `JWT_SECRET` | JWT validation (maan-security) | required for protected routes |
| `APP_CORS_ALLOWED_ORIGINS` | CORS | profile-specific |

Templates: `env/env.h2.dev`, `env/env.local.example`, `env/env.gcp.example`

---

## Docker

```bash
docker build -t arivoli-ecommerce-service .
docker run --rm --env-file env/env.local.dev -p 8084:8084 \
  --add-host=host.docker.internal:host-gateway arivoli-ecommerce-service
```

Use `SPRING_PROFILES_ACTIVE=docker` and `DB_HOST=host.docker.internal` (or join orchestration Compose network).

---

## Build & test

```bash
./gradlew clean build
```

---

## Deployment

### GCP Cloud Run (summary)

Full runbook: **[deploy/GCP.md](deploy/GCP.md)**

| Item | Value |
|------|-------|
| Port | `8084` |
| Profile | `gcp` |
| Database | Cloud SQL PostgreSQL — `arivoli_ecommerce_db` |
| Image | `…/arivoli-services/arivoli-ecommerce-service` |
| Secrets | `DB_PASSWORD`, `JWT_SECRET` via Secret Manager |

**Quick deploy:**

```bash
docker build -t asia-south1-docker.pkg.dev/arivoli-academy/arivoli-services/arivoli-ecommerce-service:latest .
docker push asia-south1-docker.pkg.dev/arivoli-academy/arivoli-services/arivoli-ecommerce-service:latest

gcloud run deploy arivoli-ecommerce-service \
  --project=arivoli-academy \
  --region=asia-south1 \
  --image=asia-south1-docker.pkg.dev/arivoli-academy/arivoli-services/arivoli-ecommerce-service:latest \
  --add-cloudsql-instances=arivoli-academy:asia-south1:arivoli-postgres-prod \
  --env-vars-file=env/env.gcp.prod.yaml \
  --set-secrets=DB_PASSWORD=academy-db-password:latest,JWT_SECRET=arivoli-jwt-secret:latest \
  --allow-unauthenticated \
  --port=8084
```

Deploy **after auth/user**, **before orchestration**. Set orchestration `ECOMMERCE_SERVICE_URL` to the Cloud Run HTTPS origin (no `/api/ecommerce` suffix).

---

## License

Apache License 2.0
