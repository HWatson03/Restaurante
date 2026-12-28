#!/usr/bin/env bash
set -euo pipefail
source "$(dirname "${BASH_SOURCE[0]}")/../lib/env.sh"
export MCP_ID_USUARIO="$(leer_env MCP_ID_USUARIO)"
export MCP_ID_SUCURSAL="$(leer_env MCP_ID_SUCURSAL)"
exec python3 -I "$RAIZ_RESTAURANTE/scripts/mcp/operaciones.py"
