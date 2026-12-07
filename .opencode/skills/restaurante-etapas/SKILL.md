---
name: restaurante-etapas
description: Avanzar una etapa del plan de implementación del restaurante (docs/plan-implementacion-por-etapas.md): elegir el alcance siguiente, separar lo bloqueado por decisiones pendientes, implementar con entregables completos y actualizar el estado con evidencia. Usar cuando el usuario pida continuar, planificar, cerrar o revisar una etapa.
---

# Avanzar etapas del plan

El plan (`docs/plan-implementacion-por-etapas.md`) es la fuente de decisiones y de estado. Esta skill define cómo avanzar sin inventar alcance.

## 1. Estado de partida (2026-12-07)

| Etapa | Estado |
| --- | --- |
| 0–2 | Cerradas. Etapa 2 con la pregunta 12 pendiente (extras, sustituciones, incompatibilidades). |
| 3 | Completada y auditada. Rendimientos y conversiones a porciones fuera hasta tener datos reales. |
| 4 | Implementada y auditada en PostgreSQL. |
| 5 | Implementada y auditada en backend. Pendiente: recorrido operativo completo (abrir → seleccionar → cobrar → descontar → cerrar), reserva vencida y QR puro verificados explícitamente. |
| 6 | Implementada. |
| 7 | En implementación (reportes e importación, V12). |
| 8 | Integración frontend en curso, sin commitear. |
| 9 | Puesta en marcha, pendiente. |

Verifica este estado antes de confiar en él: el plan puede estar más avanzado que la última revisión de esta skill.

## 2. Antes de codificar

1. Lee la sección de la etapa en el plan (sección 5), sus reglas en la sección 3 y los contratos en `docs/contratos-tecnicos-etapa-0.md`.
2. Separa el alcance en dos grupos:
   - **Desbloqueado:** depende solo de decisiones ya escritas en el plan.
   - **Bloqueado:** depende de una decisión pendiente (pregunta 12, cantidades reales de recetas, rendimientos, reglas no confirmadas).
3. Trabaja lo desbloqueado. Para lo bloqueado, no inventes la regla: deja un punto explícito y pregunta al usuario.
4. Presenta al usuario el plan corto antes de empezar si el alcance es grande (muchas migraciones o un cambio de contrato). Si es pequeño y claro, procede y explica el alcance elegido en el reporte final.

## 3. Entregables de una etapa

Cada etapa entrega, según el plan:

- Migraciones Flyway nuevas (skill `restaurante-migraciones-flyway`).
- Servicios y API (skill `restaurante-backend-modulo`), con su contrato en `backend/openapi/openapi.yaml`.
- Pantallas, si la etapa incluye integración (skill `restaurante-frontend-vben`).
- Pruebas de reglas, permisos, sucursal, idempotencia y concurrencia relevantes.
- Verificación real con PostgreSQL cuando la etapa pida validación contra base (skill `restaurante-verificacion`).

## 4. Criterio de cierre

Una etapa se marca como completada solo cuando:

- Los entregables anteriores existen en el repositorio.
- Las pruebas relevantes pasaron, con la salida resumida como evidencia.
- Las decisiones pendientes que la afectan están anotadas en el plan, no resueltas por suposición.
- El estado en el plan describe lo verificado, con comandos y resultados reales, en el mismo estilo que las etapas anteriores.

No marques una etapa como cerrada si falta una verificación exigida por el plan. Di qué falta.

## 5. Actualizar el plan

- Cambia solo el bloque de estado de la etapa que avanzó (la línea `**Estado: …**` y, si aplica, la lista de pendientes). No reescribas decisiones.
- Si descubres una contradicción entre el plan y el código, anótala en la sección 6 ("Dependencias pendientes y seguimiento") y pregunta; no cambies la decisión por tu cuenta.
- Actualiza `docs/guia-arquitectura-y-desarrollo.md` solo si cambió la arquitectura o el estado de etapas de forma relevante.

## 6. Qué no hacer

- No expandas el alcance a funciones de la sección 1 "Quedan fuera" (contabilidad formal, costo promedio, pasarela de pagos, descuentos, propinas, impuestos sobre ventas).
- No cierres una etapa porque los tests de otra etapa pasan.
- No cambies reglas confirmadas (permisos efectivos, caja por sucursal, reservas de 10 minutos, cobro atómico) para facilitar una implementación.
