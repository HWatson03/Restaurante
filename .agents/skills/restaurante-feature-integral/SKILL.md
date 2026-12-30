---
name: restaurante-feature-integral
description: "Coordinar funcionalidades entre capas o revisar un diff en busca de regresiones."
---

# Funcionalidad integral

Consulta `docs/contratos-tecnicos-etapa-0.md` y la sección aplicable de `docs/plan-implementacion-por-etapas.md`.

## Procedimiento

1. Delimita actor, sucursal, transición y efectos. Lee [Alcance](references/alcance.md) y selecciona las skills especializadas por capa.
2. Acuerda migración si procede, permiso, DTO, errores y clave antes de editar. Sigue la transacción desde la vista hasta los movimientos.

## Revisión sin edición

Rastrea cada cambio hasta el flujo afectado. Ordena hallazgos por gravedad con archivo, línea, condición e impacto. Separa problemas previos y riesgos sin cobertura. Para discrepancias del contrato consulta restaurante-integracion-api. Para investigar un incidente usa restaurante-diagnostico-incidentes.

## Control de salida

Aplica la [matriz de cierre](references/cierre.md). Un ajuste visual aislado corresponde a frontend-vben. Distingue evidencia observada y verificaciones pendientes.
