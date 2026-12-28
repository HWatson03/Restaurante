---
name: restaurante-integracion-api
description: "Comprobar que el frontend (frontend/apps/web-antd/src/api/restaurante) y el backend (controladores /api/v1/...) usan las mismas rutas, métodos y cabeceras, y que el contrato backend/openapi/openapi.yaml las documenta. Usar al cambiar un endpoint, al añadir una llamada desde la interfaz o cuando se pregunte si front y back se comunican."
---

# Integración front ↔ back

Consulta `backend/openapi/openapi.yaml` y la sección aplicable de `docs/plan-implementacion-por-etapas.md`. Sigue `AGENTS.md` §§4–6. Para editar espera aprobación del plan. El usuario compila, ejecuta typecheck y build e inicia los servidores.

## Cómo se comunican
- El frontend usa `requestClient` (`src/api/request.ts`) con `baseURL = /api` (`VITE_GLOB_API_URL`). Las rutas en `src/api/restaurante/*.ts` empiezan en `/v1/...`, así que la URL final es `/api/v1/...`.
- Vite reenvía `/api` al backend (proxy en `frontend/apps/web-antd/vite.config.ts`). En producción, el backend sirve la API en el mismo origen.
- Los errores llegan como `application/problem+json` y se traducen con `utils/errores.ts`.
- Las escrituras confirmadas llevan cabecera `Idempotency-Key` (UUID generado en el cliente).

## Procedimiento
1. Listar rutas del frontend: buscar `requestClient.(get|post|put|patch|delete)` en `src/api/restaurante`.
2. Listar rutas del backend: buscar `@GetMapping|@PostMapping|@PutMapping|@PatchMapping|@DeleteMapping` en `backend/src/main/java`, combinando con el `@RequestMapping` de clase (`/api/v1/<dominio>`).
3. Cruzar por método + ruta. Las variables `${...}` del frontend equivalen a `{...}` del backend.
4. Verificar el permiso (`@PreAuthorize`) y que la vista oculta la acción solo como comodidad.
5. Confirmar que la ruta aparece en `backend/openapi/openapi.yaml`. Si no, añadirla (regla de `AGENTS.md`).
6. Dejar al usuario: `pnpm --filter @vben/web-antd typecheck` y `pnpm exec vitest run --dom apps/web-antd/src`.


## Errores frecuentes
- Olvidar `Idempotency-Key` en una escritura: el backend la exige en operaciones de caja, ventas, inventario.
- Cambiar una ruta en el backend sin tocar `api/restaurante`: el typecheck no lo detecta.
- Usar `float` o `number` redondeado para dinero: el servidor usa `BigDecimal`; mostrar con formato de `utils/restaurante.ts`.

## Control de salida

Verifica método, ruta, cabeceras, nulabilidad, decimales y errores frente al cliente. Distingue evidencia observada y verificaciones pendientes.
