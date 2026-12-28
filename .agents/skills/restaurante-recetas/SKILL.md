---
name: restaurante-recetas
description: "Revisar versiones, ingredientes, variantes y equivalencias."
---

# Recetas versionadas

Consulta `backend/src/main/java/res/restaurante/restaurante/catalogo/RecetaService.java` y la sección aplicable de `docs/plan-implementacion-por-etapas.md`. Sigue `AGENTS.md` §§4–6. Para editar espera aprobación del plan. El usuario compila, ejecuta typecheck y build e inicia los servidores.

## Procedimiento

1. Traza variante, recetas_versiones y componentes_receta hasta unidad base. Verifica precisión y equivalencia por producto y sucursal.
2. Compara id_receta_version en la línea existente y en un pedido nuevo. En ediciones explícitas del borrador revisa recálculo y reserva.

## Evidencia del proyecto

Inspecciona `backend/src/test/java/res/restaurante/restaurante/catalogo/CatalogoEtapa2IntegrationTest.java` como referencia. Para diagnóstico autorizado consulta consulta de esquema de restaurante-db siguiendo `docs/agentes-y-mcp.md`. Revisa recetas_versiones, componentes_receta y equivalencias_producto. Para una variante sin equivalencia documenta la carencia. No uses factores de otro producto.

## Control de salida

Evita doble descuento de insumos preparados. Solicita rendimientos ausentes y deja extras y sustituciones sujetos a la pregunta 12. Distingue evidencia observada y verificaciones pendientes.
