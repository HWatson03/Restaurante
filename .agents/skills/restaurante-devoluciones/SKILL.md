---
name: restaurante-devoluciones
description: "Analizar reembolsos parciales, reposición y reversión."
---

# Devoluciones y reposición

Consulta `backend/src/main/java/res/restaurante/restaurante/ventas/VentaService.java` y la sección aplicable de `docs/plan-implementacion-por-etapas.md`. Sigue `AGENTS.md` §§4–6. Para editar espera aprobación del plan. El usuario compila, ejecuta typecheck y build e inicia los servidores.

## Procedimiento

1. En devolver verifica motivo, misma sesión, caja y sucursal. Contrasta cantidad e importe remanentes por línea bajo solicitudes concurrentes.
2. Distingue permite_devolucion de permite_reposicion. Valida condición y sigue devolucion_movimientos_inventario al lote de origen con su vencimiento.

## Evidencia del proyecto

Inspecciona `backend/src/test/java/res/restaurante/restaurante/ventas/VentaEtapa5IntegrationTest.java` como referencia. Para diagnóstico autorizado consulta auditar_devoluciones siguiendo `docs/agentes-y-mcp.md`. Verifica por separado líneas parciales, saldo de efectivo y lote original. El control agregado solo revisa la relación venta-sesión y la suma de líneas. Busca cobertura explícita de devoluciones antes de afirmar que existe.

## Control de salida

Comprueba efectivo para reembolsar incluso QR. No repongas ingredientes preparados. Revertir exige efectivo recuperado o nunca entregado y stock suficiente. Distingue evidencia observada y verificaciones pendientes.
