---
name: restaurante-frontend-vben
description: Trabajar en el frontend del restaurante (frontend/apps/web-antd, Vue 3 + Ant Design Vue sobre la plantilla Vben): pantallas, rutas con permisos, capa de API, store de sesión, formateo de dinero y errores, y pruebas. Usar cuando se toque frontend/.
---

# Frontend del restaurante (web-antd)

Solo `frontend/apps/web-antd` es la aplicación del restaurante. Los paquetes `frontend/packages/*` y `frontend/internal/*` son la plantilla base: no los modifiques salvo que el usuario lo pida explícitamente.

## 1. Antes de tocar

1. Mira una pantalla vecina en `src/views/restaurante/<modulo>/index.vue` y el módulo de API correspondiente en `src/api/restaurante/<modulo>.ts`. Copia su estructura.
2. Revisa qué permisos exige la pantalla en el backend (`acceso/Permiso.java` y el controlador). Sin eso no sabrás qué ocultar en la UI.
3. Comprueba el estado del árbol (`git status`). El frontend del restaurante aún no está commiteado: no borres ni restaures archivos de `src/` que no sean de tu tarea.

## 2. Ubicación de cada cosa

| Qué | Dónde |
| --- | --- |
| Llamadas a la API tipadas | `src/api/restaurante/<modulo>.ts`, usando `requestClient` de `#/api/request` |
| Cliente HTTP y token | `src/api/request.ts`, `src/api/core/` (plantilla) |
| Sesión, permisos efectivos, sucursal | `src/store/sesion.ts` (`useSesionStore`) |
| Rutas y permisos de página | `src/router/routes/modules/restaurante.ts`, con `meta.authority` (basta uno) |
| Dinero, cantidades, fechas, estados | `src/utils/restaurante.ts`: `formatearMonto`, `formatearCantidad`, `formatearFechaHora`, `etiquetaEstado` |
| Errores de la API | `src/utils/errores.ts` (convierte `problem+json` en mensajes) y `intentar`/`ejecutar` en `utils/restaurante.ts` |
| Pantallas | `src/views/restaurante/<modulo>/index.vue` |
| Login, primer administrador, cambio de contraseña | `src/views/_core/authentication/` |

## 3. Reglas de negocio en el frontend

- **El servidor decide.** Ocultar un botón por permiso es comodidad, no seguridad. Toda acción debe validarse en el backend.
- **Dinero:** muestra con `formatearMonto` (BOB, dos decimales). No calcules totales definitivos en el frontend; el total lo calcula el servidor.
- **Idempotencia:** toda escritura confirmada (cobro, devolución, gasto, apertura/cierre, movimiento de inventario) envía `Idempotency-Key`. Genera la clave una vez por intento de operación y reutilízala en los reintentos del mismo intento. Una clave nueva por cada clic duplica operaciones.
- **Errores:** muestra el `message` del `problem+json` y los `fieldErrors` en el formulario. No muestres detalles técnicos ni stack traces.
- **Sucursal:** la sucursal operativa viene de la sesión; el personal no la elige libremente.
- **Idioma de la interfaz:** español.

## 4. Pruebas y verificación

Desde `frontend/`:

- Pruebas de un archivo o carpeta: `pnpm exec vitest run --dom apps/web-antd/src/utils` (o la ruta concreta). El estado de la revisión era 15 pruebas en 3 archivos, todas pasando.
- Typecheck: `pnpm --filter @vben/web-antd typecheck` (en la revisión: 0 errores).
- Lint y formato de los archivos tocados: `pnpm lint`, y `pnpm format` si el usuario lo pide, porque modifica archivos.
- Visual: `pnpm dev:antd` y revisar la pantalla. Si no puedes abrir el navegador, dilo; no afirmes que la UI funciona sin haberla visto.

Añade pruebas Vitest para utilidades nuevas y para la lógica no trivial (mapeo de errores, cálculo de permisos efectivos en el store). Ubicación: `__tests__/` junto al módulo, o `*.test.ts`.

## 5. Checklist

- [ ] Llamada en `api/restaurante/`, no `fetch` directo.
- [ ] Ruta en el módulo de rutas con `meta.authority` correcto.
- [ ] Acciones ocultas según permisos, con validación en servidor.
- [ ] Dinero y cantidades con los formateadores.
- [ ] `Idempotency-Key` en escrituras confirmadas.
- [ ] Errores mostrados con `problem+json`.
- [ ] Typecheck y pruebas relevantes ejecutados.
- [ ] Sin cambios en `packages/`, `internal/` ni `node_modules/`.
