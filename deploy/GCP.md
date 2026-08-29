# GCP Cloud Run Deployment — arivoli-ecommerce-service

Deploy using:

- `SPRING_PROFILES_ACTIVE=gcp`
- `APP_ENV=dev|qa|uat|prod`
- env file from `env/env.gcp.<stage>.yaml`
- container port **8084** (same as local; do not change)

Context path: `/api/ecommerce`  
Health: `GET /api/ecommerce/actuator/health`  
Public ping: `GET /api/ecommerce/v1/ping`

## Prerequisites

- GCP project: `arivoli-academy`
- Region: `asia-south1`
- Cloud SQL **PostgreSQL** instance
- PostgreSQL user with access to `arivoli_ecommerce_db`
- Artifact Registry: `arivoli-services`
- Shared JWT secret `arivoli-jwt-secret` (same as auth/user/orchestration)

## 1. Create database

```sql
CREATE DATABASE arivoli_ecommerce_db;

GRANT ALL PRIVILEGES ON DATABASE arivoli_ecommerce_db TO academy_user;
```

Flyway runs migrations on startup (`FLYWAY_ENABLED=true`).

## 2. Build and push image

From this repository root:

```bash
gcloud auth configure-docker asia-south1-docker.pkg.dev

docker build -t asia-south1-docker.pkg.dev/arivoli-academy/arivoli-services/arivoli-ecommerce-service:latest .
docker push asia-south1-docker.pkg.dev/arivoli-academy/arivoli-services/arivoli-ecommerce-service:latest
```

## 3. Env file

Copy `env/env.gcp.example` → `env/env.gcp.prod.yaml` and set:

```yaml
SPRING_PROFILES_ACTIVE: gcp
APP_ENV: prod
INSTANCE_CONNECTION_NAME: arivoli-academy:asia-south1:arivoli-postgres-prod
DB_NAME: arivoli_ecommerce_db
DB_USERNAME: academy_user
FLYWAY_ENABLED: "true"
APP_CORS_ALLOWED_ORIGINS: https://srirajasupermart.com,https://arivoliacademy.com
```

Do **not** commit `DB_PASSWORD` — inject via Secret Manager.

## 4. Deploy to Cloud Run

```bash
gcloud run deploy arivoli-ecommerce-service \
  --project=arivoli-academy \
  --region=asia-south1 \
  --platform=managed \
  --image=asia-south1-docker.pkg.dev/arivoli-academy/arivoli-services/arivoli-ecommerce-service:latest \
  --add-cloudsql-instances=arivoli-academy:asia-south1:arivoli-postgres-prod \
  --env-vars-file=env/env.gcp.prod.yaml \
  --set-secrets=DB_PASSWORD=academy-db-password:latest,JWT_SECRET=arivoli-jwt-secret:latest \
  --allow-unauthenticated \
  --port=8084 \
  --memory=512Mi \
  --cpu=1 \
  --min-instances=0 \
  --max-instances=3
```

Do **not** set `PORT` in the env file.

## 5. Wire orchestration

After deploy, capture URL and update orchestration `env/env.gcp.<stage>.yaml`:

```bash
gcloud run services describe arivoli-ecommerce-service \
  --project=arivoli-academy --region=asia-south1 --format='value(status.url)'
```

```yaml
ECOMMERCE_SERVICE_URL: https://arivoli-ecommerce-service-xxxxx-as.a.run.app
```

Origin only — no `/api/ecommerce` suffix.

## 6. Verify

```bash
BASE=$(gcloud run services describe arivoli-ecommerce-service \
  --project=arivoli-academy --region=asia-south1 --format='value(status.url)')

curl "$BASE/api/ecommerce/actuator/health"
curl "$BASE/api/ecommerce/v1/ping"
curl "$BASE/api/ecommerce/v1/products"
```

## IAM

Default Compute Engine service account needs:

- `roles/cloudsql.client`
- `roles/secretmanager.secretAccessor`

## Notes

- Admin routes require JWT with ecommerce product permissions from auth-service.
- Prefer exposing storefront/admin via **orchestration** only; restrict direct public ingress later if needed.
- JDBC uses PostgreSQL Cloud SQL socket factory (`postgres-socket-factory`).
