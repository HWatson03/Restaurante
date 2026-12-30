---
name: restaurante-diagnostico-incidentes
description: "Investigar en lectura incidentes de UI, API o PostgreSQL y conciliar discrepancias de caja, ventas e inventario."
---

# Diagnóstico de incidentes

Consulta `backend/openapi/openapi.yaml` y la sección aplicable de `docs/plan-implementacion-por-etapas.md`.

## Procedimiento

1. Recoge método, ruta normalizada, estado RFC 9457, hora y sucursal sin cabeceras sensibles. Contrasta cliente, controlador y estado persistido.
2. Ordena hipótesis por evidencia y plantea una consulta de lectura que descarte cada una. Comprueba confirmación y reutilización de clave ante timeout.

## Discrepancias operativas

Fija sucursal, sesión y corte. Usa los diagnósticos autorizados de `docs/agentes-y-mcp.md`. Separa efectivo y QR. Un retiro o custodia posterior no altera el cierre. Sigue cada compensación hasta su origen y busca duplicados o vínculos ausentes. Para existencias reconstruye por artículo, lote y unidad base, separando reservas. Un conteo de movimientos no determina el saldo. Informa conteos y excepciones sin datos personales ni referencias de pago.

## Control de salida

No repitas cobros para reproducir. Distingue conexión fallida de cero filas y causa demostrada de hipótesis pendiente. Distingue evidencia observada y verificaciones pendientes.
