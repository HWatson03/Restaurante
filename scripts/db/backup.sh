#!/usr/bin/env bash
# Respaldo de la base del restaurante en formato custom de pg_dump.
# Se guarda en backups/ (ignorado por Git). Uso: scripts/db/backup.sh
set -euo pipefail
DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
source "$DIR/../lib/env.sh"

destino="$RAIZ_RESTAURANTE/backups"
mkdir -p "$destino"
archivo="$destino/restaurante-$(date +%Y%m%d-%H%M%S).dump"

export PGPASSWORD
PGPASSWORD="$(leer_env DB_PASSWORD)"
pg_dump "$(url_postgres)" -U "$(leer_env DB_USERNAME)" -Fc --no-owner -f "$archivo"

echo "✅ Respaldo creado: $archivo ($(du -h "$archivo" | cut -f1))"
