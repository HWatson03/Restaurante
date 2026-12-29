---
name: restaurante-frontend-vben
description: "Trabajar en el frontend del restaurante (frontend/apps/web-antd, Vue 3 + Ant Design Vue sobre la plantilla Vben): diseño UI/UX, rediseño responsive, accesibilidad, tablas, formularios, modales, punto de venta, rutas con permisos, capa de API, store de sesión, formateo de dinero y errores, y pruebas. Usar cuando se toque frontend/."
---

# Frontend del restaurante (web-antd)

Consulta `frontend/apps/web-antd/src/api/restaurante/ventas.ts` y la sección aplicable de `docs/plan-implementacion-por-etapas.md`. Sigue `AGENTS.md` §§4–6. Para editar espera aprobación del plan. El usuario compila, ejecuta typecheck y build e inicia los servidores.

Solo `frontend/apps/web-antd` es la aplicación del restaurante. Los paquetes `frontend/packages/*` y `frontend/internal/*` son la plantilla base: no los modifiques salvo que el usuario lo pida explícitamente.

## 1. Antes de tocar

1. Mira una pantalla vecina en `src/views/restaurante/<modulo>/index.vue` y el módulo de API correspondiente en `src/api/restaurante/<modulo>.ts`. Copia su estructura.
2. Revisa qué permisos exige la pantalla en el backend (`acceso/Permiso.java` y el controlador). Sin eso no sabrás qué ocultar en la UI.
3. Comprueba el estado del árbol (`git status`). No borres ni restaures archivos de `src/` que no sean de tu tarea.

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

- Pruebas de un archivo o carpeta: `pnpm exec vitest run --dom apps/web-antd/src/<archivo.test.ts>` (o la ruta concreta).
- Typecheck manual del usuario: `pnpm --filter @vben/web-antd typecheck`.
- Lint y formato de los archivos tocados: `pnpm exec eslint <archivos>`, y `pnpm format` si el usuario lo pide, porque modifica archivos.
- Arranque manual del usuario: `pnpm dev:antd` y revisar la pantalla. Si no puedes abrir el navegador, dilo; no afirmes que la UI funciona sin haberla visto.

Añade pruebas Vitest para utilidades nuevas y para la lógica no trivial (mapeo de errores, cálculo de permisos efectivos en el store). Ubicación: `__tests__/` junto al módulo, o `*.test.ts`.

## 5. Checklist

- [ ] Llamada en `api/restaurante/`, no `fetch` directo.
- [ ] Ruta en el módulo de rutas con `meta.authority` correcto.
- [ ] Acciones ocultas según permisos, con validación en servidor.
- [ ] Dinero y cantidades con los formateadores.
- [ ] `Idempotency-Key` en escrituras confirmadas.
- [ ] Errores mostrados con `problem+json`.
- [ ] La jerarquía de acciones, los colores semánticos y los paneles desplegados se distinguen en los estados del flujo.
- [ ] Las confirmaciones y los avisos transitorios del flujo siguen el patrón de [notificaciones operativas](references/diseno-ui-ux.md#notificaciones-operativas).
- [ ] Los modales y diálogos del alcance siguen el patrón de encabezado, cierre y acciones de la guía de formularios.
- [ ] Typecheck delegado al usuario y pruebas acotadas reportadas.
- [ ] Sin cambios en `packages/`, `internal/` ni `node_modules/`.

## Control de salida

Descarta respuestas tardías al cambiar sucursal y conserva la clave al reintentar el mismo cobro. Distingue evidencia observada y verificaciones pendientes.

## Diseño de interfaces

Para crear, rediseñar o revisar una pantalla, identifica quién la usa, qué necesita reconocer al entrar y cuál es su siguiente acción autorizada. Revisa ruta, layout y componentes locales. Conserva contratos, permisos y vocabulario de Yaps.

- Aplica [Diseño y accesibilidad](references/diseno-ui-ux.md) al construir UI nueva y al mejorar UI existente. Antes de entregar, revisa los componentes del alcance y corrige los desvíos del patrón.
- Para búsquedas, filtros y acciones por fila, añade [Tablas y listados](references/tablas-y-listados.md).
- Para altas, edición, validación y cualquier modal o diálogo, consulta [Formularios y modales](references/formularios-y-modales.md). Aplica el patrón al crear, modificar o revisar uno. Corrige los desvíos en los diálogos incluidos en la tarea.
- Para venta táctil, cobro y revisión de efectivo, añade [Punto de venta y caja](references/punto-de-venta.md).

Las rutas de vistas de estas guías parten de `frontend/apps/web-antd/src/views/restaurante/`. Si solo cambia la capa API, omite las guías visuales. Separa en el informe lo observado en navegador de lo deducido del código. Indica tamaños, temas, estados y recorridos probados y pendientes.
