#!/usr/bin/env bash
# Lanza el servidor MCP de PostgreSQL para la base del restaurante.
# Lee DB_URL, DB_USERNAME y DB_PASSWORD de .env y los pasa al proceso por entorno:
# la contraseña no se escribe en ningún archivo ni aparece en la configuración de opencode.
set -euo pipefail
DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
source "$DIR/../lib/env.sh"

# Construye postgresql://usuario:contraseña@host:puerto/base con la contraseña codificada.
cadena="$(DB_URL="$(leer_env DB_URL)" \
  DB_USERNAME="$(leer_env DB_USERNAME)" \
  DB_PASSWORD="$(leer_env DB_PASSWORD)" python3 -c '
import os, urllib.parse as u
p = u.urlsplit(os.environ["DB_URL"].removeprefix("jdbc:"))
usuario = u.quote(os.environ["DB_USERNAME"], safe="")
clave = u.quote(os.environ["DB_PASSWORD"], safe="")
print(f"postgresql://{usuario}:{clave}@{p.hostname}:{p.port or 5432}{p.path}")
')"

export POSTGRES_MCP_CONNECTION_STRING="$cadena"
export POSTGRES_MCP_PROFILE_NAME="restaurante-db"
unset cadena

# stdout pertenece al protocolo MCP; los avisos de npm van a stderr.
exec npx -y @microsoft/postgres-mcp@0.2.0 run --no-telemetry
