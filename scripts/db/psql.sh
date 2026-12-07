#!/usr/bin/env bash
# Abre psql contra la base del .env. Pasa los argumentos a psql.
# Ejemplos:
#   scripts/db/psql.sh                       # sesión interactiva
#   scripts/db/psql.sh -Atc "select now()"   # una consulta
# La contraseña se pasa por PGPASSWORD, nunca como argumento visible.
set -euo pipefail
source "$(dirname "${BASH_SOURCE[0]}")/../lib/env.sh"

export PGPASSWORD
PGPASSWORD="$(leer_env DB_PASSWORD)"
usuario="$(leer_env DB_USERNAME)"

exec psql "$(url_postgres)" -U "$usuario" -v ON_ERROR_STOP=1 "$@"
