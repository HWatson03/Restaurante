---
name: restaurante-code-review
description: "Revisar diffs por gravedad y riesgo de regresión."
---

# Revisión de cambios

Consulta `AGENTS.md` y la sección aplicable de `docs/plan-implementacion-por-etapas.md`. Sigue `AGENTS.md` §§4–6. Para editar espera aprobación del plan. El usuario compila, ejecuta typecheck y build e inicia los servidores.

## Procedimiento

1. Delimita git diff, git diff --cached y archivos nuevos. Sigue consumidores y pruebas del contrato modificado.
2. Traza éxito, denegación, sucursal ajena y reintento. Busca pérdida de atomicidad, redondeo anticipado y migraciones alteradas.

## Control de salida

Informa archivo, línea, condición e impacto por gravedad. Separa problemas previos y riesgos sin cobertura. Revisar no autoriza editar. Distingue evidencia observada y verificaciones pendientes.
