# Backend

Spring Boot API of Vignette, with its Flyway migrations and the Python worker that imports
[Glottolog](https://glottolog.org). **Run every command below from this `backend/` folder**: relative
paths (`data/`, `scripts/`, `.env`) are resolved from here.

| Folder | Content |
|--------|---------|
| `src/main/java/org/titiplex/` | Java sources, one README per package (start with [its README](src/main/java/org/titiplex/README.md)) |
| `src/main/resources/db/migration/` | Flyway migrations: the database schema |
| `src/main/resources/application*.properties` | configuration per profile |
| `src/test/` | tests ([how they are organized](src/test/README.md)) |
| `scripts/glottolog_worker/` | Python worker: Glottolog import and updates |
| `data/` | local runtime files (uploads, Glottolog CSV), not committed |

## Prerequisites

| Tool | Version | Used for |
|------|---------|----------|
| Java | 21+ (23 is fine) | backend |
| Maven | 3.9+ | backend build |
| Node.js + npm | 22+ | frontend |
| Python | 3 | Glottolog import |
| PostgreSQL | 15+ (Homebrew `postgresql@16` or `@18` on macOS) | database |
| Docker | any | backend tests only |

## One-time setup

1. **Install dependencies**

   ```bash
   pip3 install -r scripts/glottolog_worker/requirements.txt
   ```

2. **Start PostgreSQL**, for example `brew services start postgresql@18`.

3. **Create the user and the database**

   ```bash
   psql postgres
   ```

   ```sql
   CREATE ROLE vignette LOGIN SUPERUSER;
   CREATE DATABASE vignette OWNER vignette;
   \q
   ```

   `already exists` errors can be ignored. Check with `psql -U vignette -d vignette -c "SELECT 1;"`.

4. **Emails (optional).** Notification emails are sent by the Python worker:

   ```bash
   cp scripts/glottolog_worker/.env.example scripts/glottolog_worker/.env
   ```

   In `.env`, set `GLOTTOLOG_SMTP_USER` / `GLOTTOLOG_SMTP_FROM` (the Gmail account that **sends**) and
   `GLOTTOLOG_SMTP_PASSWORD` (a Gmail **App Password**, not the account password). Never commit `.env`.

## Running the app

| Terminal | Command | Result |
|----------|---------|--------|
| A — backend | `mvn clean spring-boot:run -Dspring-boot.run.profiles=dev` | API on http://localhost:8081 (wait for `Started Application`) |
| B — worker (optional) | `cd scripts && python3 -m glottolog_worker` | scheduled Glottolog updates |

Then start the site: see [frontend/README.md](../frontend/README.md). Swagger: http://localhost:8081/api/docs.

To run on Supabase instead, load `.env` and use the `prod` profile:

```bash
set -a; source .env; set +a
mvn clean spring-boot:run -Dspring-boot.run.profiles=prod
```

## Notification emails

| Setting | Decides |
|---------|---------|
| `scripts/glottolog_worker/.env` | the account that **sends** |
| Admin → Glottolog / Schedule → **Notification email** | the address that **receives** |

Test it with `cd scripts && python3 -m glottolog_worker.send_test_email --to you@example.com`.

## Troubleshooting

**The languages map is empty.** http://localhost:8081/api/languages/by-country should return a large
JSON. If not, run the import by hand (PostgreSQL must be up), then reload `/languages`:

```bash
cd scripts
PGHOST=localhost PGPORT=5432 PGDATABASE=vignette PGUSER=vignette PGPASSWORD= \
  python3 -m glottolog_worker --bootstrap
```

**The backend refuses to start with a Flyway or schema error.** See
[Existing databases](src/main/resources/db/migration/README.md#existing-databases).

## Tests and build

| What | Command |
|------|---------|
| Backend tests (Docker must run) | `mvn clean test` |
| Backend jar | `mvn clean package` then `java -jar target/projet-info.jar --spring.profiles.active=dev` |

How the tests are organized, what each kind checks and how to write one:
[backend tests](src/test/README.md).

## Configuration

| Profile | Database | Notes |
|---------|----------|-------|
| `dev` | PostgreSQL on `localhost:5432`, database and user `vignette`, empty password (or `DB_PASSWORD`) | port `8081`, `admin` account created at startup, first Glottolog import when empty |
| `prod` | `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | port from `PORT` (default `8081`), pool size `DB_POOL_SIZE` (default `5`) |
| tests | PostgreSQL in Docker (Testcontainers) | nothing to configure |

`pgdev` is an alias of `dev`; the former H2 mode no longer exists.

### Environment variables

```dotenv
# always
APP_JWT_SECRET=change-me
APP_STORAGE_ROOT=./data/storage          # uploaded images and audio (relative to `backend/`)

# prod: Supabase session pooler (see "Deploying on Supabase")
DB_URL=jdbc:postgresql://aws-0-<region>.pooler.supabase.com:5432/postgres?sslmode=require
DB_USERNAME=postgres.<project-ref>
DB_PASSWORD=your_password
PORT=8081
```

Any PostgreSQL works the same way, e.g. `DB_URL=jdbc:postgresql://localhost:5432/vignette`.

## Database

The schema is owned by **Flyway** only: the migrations in
[`src/main/resources/db/migration`](src/main/resources/db/migration/README.md). Hibernate only
validates (`ddl-auto=validate`) and refuses to start when an entity and its table disagree.

To change the schema: change the entity, add a new `V<next>__<description>.sql`, run `mvn test`.
Never edit a migration that already ran on a shared database.

Upgrading an older database (Hibernate-managed, or created with the first `V1`): see
[Existing databases](src/main/resources/db/migration/README.md#existing-databases).

## Deploying on Supabase

Supabase is hosted PostgreSQL: the `prod` profile only needs the connection settings.

1. In the Supabase project, open **Connect** and copy the **Session pooler** parameters (port `5432`).
   Do not use the transaction pooler (port `6543`): it breaks JDBC prepared statements and the
   worker's `LISTEN/NOTIFY`. The direct connection is IPv6-only unless you add the IPv4 option.
2. *(Optional)* Copy your local data into the still empty Supabase database. Start the local backend
   once with the current code first, so the dump carries the Flyway history:

   ```bash
   pg_dump -U vignette --no-owner --no-privileges vignette \
     | psql "postgresql://postgres.<project-ref>:<password>@aws-0-<region>.pooler.supabase.com:5432/postgres?sslmode=require"
   ```

3. Start the backend with the `prod` profile and the [environment variables](#environment-variables).
   On an empty database, Flyway creates the schema.
4. Give the Python worker the same database in its `.env`:

   ```dotenv
   DATABASE_URL=postgresql://postgres.<project-ref>:<password>@aws-0-<region>.pooler.supabase.com:5432/postgres?sslmode=require
   ```

5. **Turn the Supabase Data API off** (or remove `public` from its exposed schemas). Spring is the
   only client; otherwise tables such as `user_` can be read with the project's `anon` key, as they
   have no row-level security.
6. Make every schema change through Flyway: no edits in the Supabase dashboard, no Supabase CLI migrations.

Uploaded files are not in the database: they stay under `APP_STORAGE_ROOT`, back them up separately.

## API documentation

| Where | URL |
|-------|-----|
| Local Swagger UI | http://localhost:8081/api/docs |
| Local OpenAPI JSON | http://localhost:8081/api/docs/openapi |
| Published | https://titiplex.github.io/vignette/ |

A GitHub Actions workflow builds the backend, exports the OpenAPI spec and publishes `docs/` to
GitHub Pages. See [API_DOCUMENTATION.md](../API_DOCUMENTATION.md).

