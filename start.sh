#!/usr/bin/env bash
#
# Starts Vignette locally: backend (API on :8081) then frontend (site on :5173).
# Safe to run again and again: it only installs or creates what is missing, stops a
# previous run still holding the ports, and rebuilds the backend from a clean state.
#
#   ./start.sh          local PostgreSQL (profile dev, account admin / admin12345)
#   ./start.sh prod     Supabase, with the DB_* settings from backend/.env
#
# Ctrl+C stops both. Backend logs: backend/app.log
set -euo pipefail

ROOT="$(cd "$(dirname "$0")" && pwd)"
PROFILE="${1:-dev}"
BACKEND_PORT=8081
FRONTEND_PORT=5173
BACKEND_LOG="$ROOT/backend/app.log"
BACKEND_TIMEOUT_S=600

step() { printf '\033[1;34m▶ %s\033[0m\n' "$*"; }
ok()   { printf '\033[1;32m✔ %s\033[0m\n' "$*"; }
fail() { printf '\033[1;31m✖ %s\033[0m\n' "$*" >&2; exit 1; }

case "$PROFILE" in
  dev|prod) ;;
  *) fail "Profil inconnu : $PROFILE (utiliser dev ou prod)" ;;
esac

# --- Tools -----------------------------------------------------------------------
for cmd in java mvn node npm python3 lsof; do
  command -v "$cmd" >/dev/null 2>&1 || fail "$cmd est introuvable : installe-le d'abord (voir backend/README.md)."
done

# --- Stop a previous run still holding the ports ------------------------------------
free_port() {
  local port=$1 pids
  pids=$(lsof -ti "tcp:$port" -sTCP:LISTEN 2>/dev/null || true)
  [ -z "$pids" ] && return 0
  step "Port $port encore pris par un ancien lancement ($(ps -o comm= -p "${pids%%$'\n'*}" | xargs basename)) : arrêt"
  kill $pids 2>/dev/null || true
  for _ in 1 2 3 4 5 6 7 8 9 10; do
    sleep 1
    lsof -ti "tcp:$port" -sTCP:LISTEN >/dev/null 2>&1 || return 0
  done
  kill -9 $(lsof -ti "tcp:$port" -sTCP:LISTEN 2>/dev/null) 2>/dev/null || true
}
free_port "$BACKEND_PORT"
free_port "$FRONTEND_PORT"

# --- Database -----------------------------------------------------------------------
if [ "$PROFILE" = prod ]; then
  [ -f "$ROOT/backend/.env" ] || fail "backend/.env introuvable : il faut DB_URL, DB_USERNAME et DB_PASSWORD."
  set -a; source "$ROOT/backend/.env"; set +a
  : "${DB_URL:?DB_URL manque dans backend/.env}"
  ok "Base Supabase (backend/.env)"
else
  command -v psql >/dev/null 2>&1 || fail "psql est introuvable : installe PostgreSQL (brew install postgresql@18)."
  if ! pg_isready -q -h localhost -p "${PGPORT:-5432}"; then
    formula=$(brew services list 2>/dev/null | awk '/^postgresql/ {print $1}' | sort -V | tail -1 || true)
    [ -n "$formula" ] || fail "PostgreSQL ne tourne pas sur le port ${PGPORT:-5432}. Lance-le puis relance ./start.sh."
    step "Démarrage de PostgreSQL ($formula)"
    brew services start "$formula" >/dev/null
    for _ in $(seq 1 20); do pg_isready -q -h localhost -p "${PGPORT:-5432}" && break; sleep 1; done
    pg_isready -q -h localhost -p "${PGPORT:-5432}" || fail "PostgreSQL ne répond pas."
  fi
  sql() { psql -h localhost -p "${PGPORT:-5432}" -d postgres -tAqc "$1"; }
  [ "$(sql "SELECT 1 FROM pg_roles WHERE rolname = 'vignette'")" = 1 ] \
    || { step "Création de l'utilisateur PostgreSQL vignette"; sql "CREATE ROLE vignette LOGIN SUPERUSER"; }
  [ "$(sql "SELECT 1 FROM pg_database WHERE datname = 'vignette'")" = 1 ] \
    || { step "Création de la base vignette"; sql "CREATE DATABASE vignette OWNER vignette"; }
  ok "PostgreSQL local prêt (base vignette)"
fi

# --- Dependencies (only when missing or changed) ------------------------------------
if ! python3 -c "import psycopg" >/dev/null 2>&1; then
  step "Installation des dépendances Python du worker Glottolog"
  python3 -m pip install -q -r "$ROOT/backend/scripts/glottolog_worker/requirements.txt" \
    || python3 -m pip install -q --user -r "$ROOT/backend/scripts/glottolog_worker/requirements.txt"
fi

if [ ! -d "$ROOT/frontend/node_modules" ] \
   || [ "$ROOT/frontend/package-lock.json" -nt "$ROOT/frontend/node_modules/.package-lock.json" ]; then
  step "Installation des dépendances du frontend (npm install)"
  (cd "$ROOT/frontend" && npm install --no-audit --no-fund --loglevel=error)
fi
ok "Dépendances à jour"

# --- Backend ------------------------------------------------------------------------
BACKEND_PID=""
cleanup() {
  trap - EXIT INT TERM
  echo
  step "Arrêt"
  [ -n "$BACKEND_PID" ] && kill "$BACKEND_PID" 2>/dev/null || true
  free_port "$BACKEND_PORT" >/dev/null 2>&1 || true
  free_port "$FRONTEND_PORT" >/dev/null 2>&1 || true
}
trap cleanup EXIT INT TERM

step "Démarrage du backend (profil $PROFILE) — logs : backend/app.log"
# "clean" removes stale compiled classes (iCloud copies such as "Application 2.class")
(cd "$ROOT/backend" && exec mvn -q clean spring-boot:run -Dspring-boot.run.profiles="$PROFILE") \
  >"$BACKEND_LOG" 2>&1 &
BACKEND_PID=$!

waited=0
until lsof -ti "tcp:$BACKEND_PORT" -sTCP:LISTEN >/dev/null 2>&1; do
  if ! kill -0 "$BACKEND_PID" 2>/dev/null; then
    printf '\n'
    tail -n 40 "$BACKEND_LOG" >&2
    fail "Le backend s'est arrêté (dernières lignes ci-dessus, tout est dans backend/app.log)."
  fi
  [ "$waited" -ge "$BACKEND_TIMEOUT_S" ] && fail "Le backend n'a pas démarré en ${BACKEND_TIMEOUT_S}s (voir backend/app.log)."
  printf '.'
  sleep 2
  waited=$((waited + 2))
done
printf '\n'
ok "API prête sur http://localhost:$BACKEND_PORT (Swagger : http://localhost:$BACKEND_PORT/api/docs)"
[ "$PROFILE" = dev ] && ok "Compte : admin / admin12345"

# --- Frontend (foreground; Ctrl+C stops everything) ---------------------------------
step "Démarrage du frontend sur http://localhost:$FRONTEND_PORT"
cd "$ROOT/frontend"
npm run dev -- --port "$FRONTEND_PORT" --strictPort
