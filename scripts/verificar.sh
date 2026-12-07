#!/usr/bin/env bash
# Verificación rápida y sin base de datos: compila el backend y ejecuta
# pruebas + typecheck del frontend. Sale con código != 0 si algo falla.
# Uso: scripts/verificar.sh [backend|frontend|todo]   (por defecto: todo)
set -uo pipefail
RAIZ="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
objetivo="${1:-todo}"
fallos=0

paso() {  # paso NOMBRE COMANDO...
  local nombre="$1"; shift
  local log
  log="$(mktemp)"
  if "$@" >"$log" 2>&1; then
    echo "✅ $nombre"
  else
    echo "❌ $nombre (últimas líneas):"
    tail -n 15 "$log" | sed 's/^/   /'
    fallos=$((fallos + 1))
  fi
  rm -f "$log"
}

if [[ "$objetivo" == "backend" || "$objetivo" == "todo" ]]; then
  paso "Backend: compilación (offline, sin pruebas)" \
    "$RAIZ/backend/mvnw" -o -q -f "$RAIZ/backend/pom.xml" -DskipTests compile
fi

if [[ "$objetivo" == "frontend" || "$objetivo" == "todo" ]]; then
  paso "Frontend: pruebas unitarias web-antd" \
    bash -c "cd '$RAIZ/frontend' && pnpm exec vitest run --dom apps/web-antd/src"
  paso "Frontend: typecheck web-antd" \
    bash -c "cd '$RAIZ/frontend' && pnpm --filter @vben/web-antd typecheck"
fi

if (( fallos > 0 )); then
  echo "Resultado: $fallos verificación(es) fallaron."
  exit 1
fi
echo "Resultado: todo OK."
