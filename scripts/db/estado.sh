#!/usr/bin/env bash
# Estado de la base del restaurante (solo lectura):
#  - conexión
#  - migraciones aplicadas (flyway_schema_history) frente a los archivos del repositorio
set -euo pipefail
DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
source "$DIR/../lib/env.sh"
PSQL="$DIR/psql.sh"
MIGRACIONES="$RAIZ_RESTAURANTE/backend/src/main/resources/db/migration"

if ! "$PSQL" -Atc "select 1" >/dev/null 2>&1; then
  echo "❌ No se pudo conectar con la base de .env (revisa que PostgreSQL esté activo)."
  exit 1
fi

echo "✅ Conexión OK -> base: $("$PSQL" -Atc "select current_database()")"
echo "   Servidor: $("$PSQL" -Atc "show server_version")"

if [[ "$("$PSQL" -Atc "select to_regclass('public.flyway_schema_history') is not null")" != "t" ]]; then
  echo "⚠️  La base no tiene flyway_schema_history: Flyway aún no se ha ejecutado aquí."
  exit 0
fi

echo
echo "Migraciones aplicadas:"
"$PSQL" -Atc "select lpad(version, 4) || '  ' || (case when success then 'OK   ' else 'FALLO' end) || '  ' || description || '  ' || installed_on::date from flyway_schema_history where version is not null order by installed_rank"

ultima_aplicada="$("$PSQL" -Atc "select coalesce(max(version::int), 0) from flyway_schema_history where success and version ~ '^[0-9]+$'")"
ultima_repo="$(ls "$MIGRACIONES" | sed -nE 's/^V([0-9]+)__.*\.sql$/\1/p' | sort -n | tail -1)"

echo
echo "Última aplicada: V$ultima_aplicada   |   Última en el repositorio: V$ultima_repo"
pendientes="$(ls "$MIGRACIONES" | sed -nE 's/^V([0-9]+)__(.*)\.sql$/\1 \2/p' | sort -n | awk -v a="$ultima_aplicada" '$1 > a')"
if [[ -n "$pendientes" ]]; then
  echo "⚠️  Migraciones del repositorio que la base aún no tiene (Flyway las aplicará al arrancar la API):"
  echo "$pendientes" | sed 's/^/   V/'
else
  echo "✅ La base está al día con el repositorio."
fi
