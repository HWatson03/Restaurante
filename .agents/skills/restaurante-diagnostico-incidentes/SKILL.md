---
name: restaurante-diagnostico-incidentes
description: "Aislar errores de API, UI o PostgreSQL sin cambios."
---

# Diagnóstico de incidentes

Consulta `backend/openapi/openapi.yaml` y la sección aplicable de `docs/plan-implementacion-por-etapas.md`. Sigue `AGENTS.md` §§4–6. Para editar espera aprobación del plan. El usuario compila, ejecuta typecheck y build e inicia los servidores.

## Procedimiento

1. Recoge método, ruta normalizada, estado RFC 9457, hora y sucursal sin cabeceras sensibles. Contrasta cliente, controlador y estado persistido.
2. Ordena hipótesis por evidencia y plantea una consulta de lectura que descarte cada una. Comprueba confirmación y reutilización de clave ante timeout.

## Control de salida

No repitas cobros para reproducir. Distingue conexión fallida de cero filas y causa demostrada de hipótesis pendiente. Distingue evidencia observada y verificaciones pendientes.
