#!/usr/bin/env bash
# Lectura de .env sin ejecutarlo y sin imprimir valores secretos.
# Uso desde otro script:  source "$(dirname "$0")/../lib/env.sh"

RAIZ_RESTAURANTE="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
ARCHIVO_ENV="${ARCHIVO_ENV:-$RAIZ_RESTAURANTE/.env}"

# leer_env CLAVE: imprime el valor de CLAVE en .env (vacío si no existe).
leer_env() {
  local clave="$1"
  [[ -f "$ARCHIVO_ENV" ]] || { echo "Falta el archivo $ARCHIVO_ENV" >&2; return 1; }
  grep -m1 "^${clave}=" "$ARCHIVO_ENV" | cut -d= -f2- | tr -d '\r' || true
}

# url_postgres [BASE]: convierte DB_URL (jdbc:postgresql://host:port/base) en
# postgresql://host:port/BASE, sin credenciales. BASE por defecto es la de .env.
url_postgres() {
  DB_URL="$(leer_env DB_URL)" python3 -c '
import os, sys, urllib.parse as u
p = u.urlsplit(os.environ["DB_URL"].removeprefix("jdbc:"))
base = sys.argv[1] if len(sys.argv) > 1 and sys.argv[1] else p.path.lstrip("/")
print(f"postgresql://{p.hostname}:{p.port or 5432}/{base}")
' "${1:-}"
}
