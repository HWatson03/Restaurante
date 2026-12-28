---
name: restaurante-caja-revision
description: "Revisar el registro de caja del restaurante (sesiones, depósitos, retiros, gastos, custodia, cierres y correcciones): reglas de negocio, endpoints, pruebas y consultas de verificación. Usar cuando el usuario pregunte por la caja, sus cierres, diferencias o si funciona."
---

# Revisión de caja

Consulta `backend/src/main/java/res/restaurante/restaurante/caja/CajaService.java` y la sección aplicable de `docs/plan-implementacion-por-etapas.md`. Sigue `AGENTS.md` §§4–6. Para editar espera aprobación del plan. El usuario compila, ejecuta typecheck y build e inicia los servidores.

## Fuentes de verdad
- Reglas: `docs/plan-implementacion-por-etapas.md`, etapa 4 y sección 3.3 (caja e inventario).
- Código: `backend/.../caja/CajaService.java`, `CajaController.java`, entidades en `caja/entidad/`.
- Esquema: V8 (categorías, sesiones, movimientos, gastos, comprobantes) y V9 (reglas por sucursal, custodia, reconciliación).
- Frontend: `frontend/apps/web-antd/src/views/restaurante/caja/index.vue` y `api/restaurante/caja.ts`.

## Reglas que deben cumplirse
1. Una sola sesión abierta por sucursal (índice único parcial en PostgreSQL).
2. Un gasto en efectivo se rechaza si el saldo es insuficiente; un gasto por otro medio no altera el efectivo.
3. Ningún movimiento se registra sobre una caja cerrada.
4. Retiros posteriores al cierre van a custodia, no alteran el cierre.
5. La apertura vinculada a custodia registra la diferencia frente al efectivo pendiente.
6. Cierres con diferencia o realizados por otra persona exigen motivo.
7. Correcciones de gastos cerrados: movimiento compensatorio en caja abierta, nunca editar el cierre.
8. Escrituras con `Idempotency-Key` (máximo 128 caracteres, `IdempotenciaApi.MAX_LONGITUD`).

## Procedimiento
1. Leer las reglas del plan y el servicio. Confirmar que cada regla tiene código y prueba.
2. Dejar al usuario la prueba focalizada: `./backend/mvnw -f backend/pom.xml -Dtest=CajaEtapa4IntegrationTest,CajaRulesTest,ComprobanteGastoServiceTest test`. Requiere PostgreSQL; ver la advertencia sobre datos en `restaurante-verificacion`.
3. Si hay datos reales, verificar con `restaurante-base-datos`:
   - Sesiones abiertas por sucursal (debe ser ≤ 1).
   - Reconstruir saldo según CajaService incluyendo efectivo y reembolsos, excluyendo QR y custodia posterior.
4. Reportar lo que se comprobó contra lo que solo se leyó.


## No hacer
- No editar cierres ni sesiones cerradas para corregir saldos.
- No inventar fondos iniciales, responsables ni categorías de gasto.

## Evidencia del proyecto

Inspecciona `backend/src/test/java/res/restaurante/restaurante/caja/CajaEtapa4IntegrationTest.java` como referencia. Para diagnóstico autorizado consulta consultar_estado_cajas y detectar_diferencias_caja siguiendo `docs/agentes-y-mcp.md`. Una diferencia registrada puede ser válida. Revisa si hay motivo, actor y custodia. Ninguno de los dos conteos prueba por sí solo la corrección de un saldo.

## Control de salida

Prueba dos aperturas concurrentes y compara custodia pendiente con la apertura siguiente. Distingue evidencia observada y verificaciones pendientes.
