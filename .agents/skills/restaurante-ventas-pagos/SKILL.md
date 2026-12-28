---
name: restaurante-ventas-pagos
description: "Revisar borradores, cobros mixtos, reservas y reintentos."
---

# Ventas y pagos

Consulta `backend/src/main/java/res/restaurante/restaurante/ventas/VentaService.java` y la sección aplicable de `docs/plan-implementacion-por-etapas.md`. Sigue `AGENTS.md` §§4–6. Para editar espera aprobación del plan. El usuario compila, ejecuta typecheck y build e inicia los servidores.

## Procedimiento

1. Traza pedidos_borrador, pedido_lineas y pedido_reservas por pedido y revisión. Comprueba caja abierta, responsable, receta y precio fijados.
2. En cobrar contrasta total BigDecimal, suma de pagos y QR confirmado. Sigue en una transacción venta, pagos, liberación, consumo y caja.

## Evidencia del proyecto

Inspecciona `backend/src/test/java/res/restaurante/restaurante/ventas/VentaEtapa5IntegrationTest.java` como referencia. Para diagnóstico autorizado consulta verificar_integridad_ventas y detectar_inconsistencias_pagos siguiendo `docs/agentes-y-mcp.md`. Compara el número de ventas antes y después de reintentar. Una suma correcta no descarta dos ventas distintas. Traza también la relación con el pedido y la clave sin mostrar su valor.

## Control de salida

El efectivo del cajón excluye QR. Dos reintentos idénticos dejan una sola venta y consumo. Comprueba también reserva vencida y clave con contenido distinto. Distingue evidencia observada y verificaciones pendientes.
