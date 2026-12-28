---
name: restaurante-inventario
description: "Investigar lotes, merma, reservas, conteos y disponibilidad."
---

# Inventario y reservas

Consulta `backend/src/main/java/res/restaurante/restaurante/inventario/InventarioService.java` y la sección aplicable de `docs/plan-implementacion-por-etapas.md`. Sigue `AGENTS.md` §§4–6. Para editar espera aprobación del plan. El usuario compila, ejecuta typecheck y build e inicia los servidores.

## Procedimiento

1. Fija sucursal, producto y unidad base. Calcula por separado cantidades por lote y reservas vigentes. Excluye vencidos y sigue el orden de entrada.
2. Localiza bloqueos al disputar la última unidad y durante un conteo. Revisa liberación al cancelar o expirar a los diez minutos.

## Evidencia del proyecto

Inspecciona `backend/src/test/java/res/restaurante/restaurante/inventario/InventarioEtapa3IntegrationTest.java` como referencia. Para diagnóstico autorizado consulta consultar_movimientos_inventario siguiendo `docs/agentes-y-mcp.md`. El conteo por tipo no equivale al saldo. Para validar cantidades reconstruye un único artículo por lote en unidad base. No sumes insumos de unidades diferentes.

## Control de salida

Reservar reduce disponible sin modificar existencia física. Al cobrar comprueba una sola salida y liberación atómica. Distingue evidencia observada y verificaciones pendientes.
