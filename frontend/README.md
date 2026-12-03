# Frontend

Vue 3 site of Vignette, built with Vite. Run every command below from this `frontend/` folder.

## Run

Start the backend first ([backend/README.md](../backend/README.md)): the dev server forwards every
`/api` request to http://localhost:8081 (see `vite.config.js`). Then:

```bash
npm install      # first time, and after package.json changes
npm run dev      # http://localhost:5173
```

Useful pages: `/languages` (map), `/admin` (admin dashboard).

## Commands

| Command | Does |
|---------|------|
| `npm run dev` | dev server with hot reload |
| `npm run build` | production build in `dist/` |
| `npm run preview` | serves the production build |
| `npm run test:run` | unit tests (Vitest) |
| `npm run e2e` | end-to-end tests (Playwright) |
| `npm run geo:small-countries` | rebuilds `src/assets/geo/small-countries-50m.json` after a `world-atlas` upgrade |

How the tests are organized and how to write one: [tests/README.md](tests/README.md).

## Layout

| Folder | Content |
|--------|---------|
| `src/views/` | one component per page |
| `src/router/` | routes and access guards |
| `src/components/` | reusable components (`maps/`, `scenario/`, `community/`, `admin/`, `ui/`) |
| `src/composables/` | shared state and logic (`useAuth`, `useVoiceTakes`, `useNotifications`…) |
| `src/api/` | API clients, one file per domain; `rest.js` holds the common `fetch` wrapper |
| `src/utils/` | pure helpers (storyboard layout, exports, audio trimming, map shapes…) |
| `src/styles/` | global CSS split by area; `tokens.css` holds the design tokens |
| `src/assets/` | images and data bundled with the app |

A guided tour of the creation screens (FR): [docs/volet-creation.md](../docs/volet-creation.md).
