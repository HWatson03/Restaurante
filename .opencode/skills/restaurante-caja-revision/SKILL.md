---
name: restaurante-caja-revision
description: Revisar el registro de caja del restaurante (sesiones, depósitos, retiros, gastos, custodia, cierres y correcciones): reglas de negocio, endpoints, pruebas y consultas de verificación. Usar cuando el usuario pregunte por la caja, sus cierres, diferencias o si funciona.
---

# Revisión de caja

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
2. Ejecutar la prueba focalizada: `./backend/mvnw -f backend/pom.xml -Dtest=CajaEtapa4IntegrationTest,CajaRulesTest,ComprobanteGastoServiceTest test`. Requiere PostgreSQL; ver la advertencia sobre datos en `restaurante-verificacion`.
3. Si hay datos reales, verificar con `restaurante-base-datos`:
   - Sesiones abiertas por sucursal (debe ser ≤ 1).
   - Saldo esperado = fondo + depósitos − retiros − gastos en efectivo ± ajustes, por sesión.
4. Reportar lo que se comprobó contra lo que solo se leyó.

## Estado conocido (2026-12-11)
- Etapa 4 marcada como implementada y auditada en PostgreSQL con 12 pruebas focalizadas.
- La base de desarrollo no tiene sesiones de caja: el flujo real (apertura → movimientos → cierre) no se ha ejercido con datos.
- Frontend de caja implementado en la vista (depósitos, retiros, cierre, gastos, corrección); no se ha probado contra el backend en ejecución.

## No hacer
- No editar cierres ni sesiones cerradas para corregir saldos.
- No inventar fondos iniciales, responsables ni categorías de gasto.
