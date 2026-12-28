---
name: restaurante-reportes
description: "Revisar exportación, importación Excel, filtros y archivo histórico."
---

# Reportes e importación

Consulta `backend/src/main/java/res/restaurante/restaurante/reportes/ReportesService.java` y la sección aplicable de `docs/plan-implementacion-por-etapas.md`. Sigue `AGENTS.md` §§4–6. Para editar espera aprobación del plan. El usuario compila, ejecuta typecheck y build e inicia los servidores.

## Procedimiento

1. Define unidad de fila, fecha operativa y sucursal. Compara permiso y filtros de vista, exportación e históricos, incluso al cruzar medianoche.
2. Agrupa pagos, líneas y devoluciones por separado antes de unir por venta. Para Excel inspecciona ImportacionExcelService con filas sintéticas inválidas y repetidas.

## Evidencia del proyecto

Inspecciona `backend/src/test/java/res/restaurante/restaurante/reportes/ReportesEtapa7IntegrationTest.java` como referencia. Para diagnóstico autorizado consulta detectar_inconsistencias_pagos siguiendo `docs/agentes-y-mcp.md`. Contrasta un rango sin operaciones, un día con devolución parcial y una sesión que cruza el límite del filtro. Distingue totales históricos y registros activos.

## Control de salida

Contrasta total sin paginar y exportado con idénticos filtros. Un conjunto vacío no acredita conciliación. Distingue evidencia observada y verificaciones pendientes.
