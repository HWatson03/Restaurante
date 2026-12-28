---
name: restaurante-auditoria
description: "Conciliar historia de caja, ventas e inventario en lectura."
---

# Auditoría operativa

Consulta `backend/src/main/java/res/restaurante/restaurante/caja/CajaService.java` y la sección aplicable de `docs/plan-implementacion-por-etapas.md`. Sigue `AGENTS.md` §§4–6. Para editar espera aprobación del plan. El usuario compila, ejecuta typecheck y build e inicia los servidores.

## Procedimiento

1. Fija sucursal, sesión y corte. Agrupa movimientos por origen y signo según el servicio. Aísla QR y custodia posterior.
2. Compara esperado, contado y diferencia. Rastrea devoluciones hasta la venta y reposiciones hasta la salida original. Distingue duplicados y vínculos ausentes.

## Evidencia del proyecto

Inspecciona `backend/src/test/java/res/restaurante/restaurante/caja/CajaRulesTest.java` como referencia. Para diagnóstico autorizado consulta detectar_diferencias_caja y auditar_devoluciones siguiendo `docs/agentes-y-mcp.md`. Conserva una fila de evidencia por tipo de discrepancia con periodo, alcance y conteo. No expongas motivos personales ni referencias de pago.

## Control de salida

Un retiro posterior no altera el cierre. Entrega conteos, excepciones y posibles compensaciones sujetas a aprobación. Distingue evidencia observada y verificaciones pendientes.
