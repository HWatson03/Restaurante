#!/usr/bin/env bash
# Crea una base separada para las pruebas de integración (restaurante_test), para que
# la suite no escriba en la base de desarrollo. No ejecuta pruebas.
# Uso: scripts/db/crear-base-pruebas.sh [nombre_base]
set -euo pipefail
DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
source "$DIR/../lib/env.sh"

nombre="${1:-restaurante_test}"
if [[ ! "$nombre" =~ ^[a-z_][a-z0-9_]*$ ]]; then
  echo "❌ Nombre de base no válido: $nombre" >&2
  exit 1
fi

export PGPASSWORD
PGPASSWORD="$(leer_env DB_PASSWORD)"
usuario="$(leer_env DB_USERNAME)"
mantenimiento="$(url_postgres postgres)"

existe="$(psql "$mantenimiento" -U "$usuario" -Atc "select 1 from pg_database where datname='$nombre'")"
if [[ "$existe" == "1" ]]; then
  echo "ℹ️  La base $nombre ya existe."
else
  psql "$mantenimiento" -U "$usuario" -v ON_ERROR_STOP=1 -c "CREATE DATABASE \"$nombre\""
  echo "✅ Base $nombre creada."
fi

cat <<EOF

Para ejecutar las pruebas contra esta base, sobrescribe solo DB_URL al lanzar Maven:
  DB_URL=jdbc:postgresql://localhost:5432/$nombre ./backend/mvnw -f backend/pom.xml test
Confirma antes que la sobrescritura de DB_URL desde el entorno tiene efecto
(consulta backend/src/main/resources/application.properties).
EOF
