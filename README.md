# Vignette

<p align="center">
  <img src="https://img.shields.io/badge/status-active-2ea44f" alt="status">
  <img src="https://img.shields.io/badge/backend-Spring%20Boot-6DB33F" alt="Spring Boot">
  <img src="https://img.shields.io/badge/frontend-Vue%203-42b883" alt="Vue 3">
  <img src="https://img.shields.io/badge/database-PostgreSQL-4169E1" alt="PostgreSQL">
  <img src="https://img.shields.io/badge/docs-OpenAPI-orange" alt="OpenAPI">
  <img src="https://img.shields.io/badge/license-GPLv3-blue" alt="GPLv3">
</p>

<p align="center">
  Storyboard-based platform for language documentation, learning, and audio-rich scenario exploration.
  <br>
  <a href="https://titiplex.github.io/vignette/">API docs</a> ·
  <a href="#quick-start">Quick start</a> ·
  <a href="https://protolabo.github.io/vignette/">Project report (FR)</a> ·
  <a href="docs/volet-creation.md">Creation guide (FR)</a>
</p>

---

* [About](#about)
* [Tech stack](#tech-stack)
* [Repository layout](#repository-layout)
* [Quick start](#quick-start)
* [Tests and build](#tests-and-build)
* [Documentation](#documentation)
* [Contributing](#contributing)

---

## About

**Vignette** lets people build **storyboards** (scenarios made of scene images, audio, transcriptions
and translations) to document and teach **low-resource languages**. It targets children learning a
language, communities sharing content, and linguists.

|                  |                                                                              |
|------------------|------------------------------------------------------------------------------|
| **Author**       | Titouan JOHANNY                                                              |
| **Contributors** | Ryan Sari, Léa Hemidj, Ariane Laverrière, Marina Traore ([all](CONTRIBUTORS.md)) |
| **Context**      | IFT-3150, Université de Montréal (2026), supervised by Louis-Edouard LAFONTANT |
| **Universities** | Université de Montréal · Avignon Université                                  |
| **License**      | GPL-3.0                                                                      |

## Tech stack

| Part | Technology |
|------|------------|
| Backend | Java 21, Spring Boot, Spring Security (JWT), Spring Data JPA, Flyway |
| Frontend | Vue 3, Vite, Vitest, Playwright |
| Database | PostgreSQL everywhere: local, tests (Testcontainers), production (Supabase) |
| Language data | [Glottolog](https://glottolog.org), imported by a Python worker |
| API docs | springdoc-openapi (Swagger UI), published on GitHub Pages |

## Repository layout

```text
.
├── backend/     Spring Boot API, Flyway migrations, Python Glottolog worker   → backend/README.md
├── frontend/    Vue 3 site (Vite)                                              → frontend/README.md
└── docs/        guides (FR) and the API docs published on GitHub Pages
```

Each part has its own README with the full setup, configuration and deployment details.

## Quick start

Needs Java 21+, Maven 3.9+, Node.js 22+, Python 3 and PostgreSQL 15+. From the project root:

```bash
./start.sh          # local PostgreSQL (profile dev)
./start.sh prod     # Supabase, using the DB_* settings in backend/.env
```

Open http://localhost:5173 and log in with `admin` / `admin12345` (`dev` only). `Ctrl+C` stops
everything; backend logs are in `backend/app.log`. The script can be run again at any time: it
only creates or installs what is missing and stops a previous run first.

To start each part by hand instead: [backend/README.md](backend/README.md) ·
[frontend/README.md](frontend/README.md).

## Tests and build

| What | Command |
|------|---------|
| Backend tests (Docker must run) | `cd backend && mvn clean test` |
| Frontend tests | `cd frontend && npm run test:run` (end-to-end: `npm run e2e`) |
| Backend jar | `cd backend && mvn clean package` |
| Frontend build | `cd frontend && npm run build` |

## Documentation

| Topic | Where |
|-------|-------|
| Backend setup, configuration, database, Supabase deployment | [backend/README.md](backend/README.md) |
| Backend architecture | [backend/src/main/java/org/titiplex/README.md](backend/src/main/java/org/titiplex/README.md) |
| Frontend | [frontend/README.md](frontend/README.md) |
| API (Swagger / OpenAPI) | [API_DOCUMENTATION.md](API_DOCUMENTATION.md) · [published docs](https://titiplex.github.io/vignette/) |
| API data model (FR) | [docs/modele-donnees-dto.md](docs/modele-donnees-dto.md) |
| Creation and community guides (FR) | [docs/volet-creation.md](docs/volet-creation.md) · [docs/volet-communaute.md](docs/volet-communaute.md) |
| Glottolog import (FR) | [docs/glottolog-import.md](docs/glottolog-import.md) |

## Contributing

1. Fork the repository and create a branch.
2. Make focused changes, with tests.
3. Open a pull request.

Ideas for later: richer admin tooling, Docker-based local setup, seeded demo content, better
contributor onboarding.

- Contributors: [CONTRIBUTORS.md](CONTRIBUTORS.md)
- Security issues: [SECURITY.md](SECURITY.md)
- API documentation: [API_DOCUMENTATION.md](API_DOCUMENTATION.md)
- Code of conduct: [CODE_OF_CONDUCT.md](CODE_OF_CONDUCT.md)
- License: [GPL-3.0](LICENSE)
