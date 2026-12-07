# Guía de arquitectura y desarrollo — Yaps Restaurante

Documento de referencia para personas y agentes. Explica cómo está construido el sistema, dónde vive cada cosa y cómo seguir construyendo sin romper las decisiones ya tomadas. Las reglas obligatorias están en `AGENTS.md`; los procedimientos paso a paso, en `.opencode/skills/`. Las decisiones de negocio y el orden de etapas están en `plan-implementacion-por-etapas.md`.

Fecha de la revisión: 2026-12-07.

## 1. Qué es el sistema

Sistema de restaurante multi-sucursal: configuración del menú y recetas, inventario por lotes con vencimiento, reservas de stock, caja por sucursal, pedidos y cobros mixtos (efectivo/QR), devoluciones, consumos internos, gastos y reportes. Es una aplicación conectada (sin modo offline) con una API REST y un panel web de administración.

## 2. Mapa del repositorio

```
restaurante/
├── AGENTS.md                      # Reglas para agentes (leer primero)
├── opencode.json                  # Configuración de opencode: instrucciones y permisos
├── .opencode/skills/              # Skills de procedimiento (se cargan bajo demanda)
├── docs/                          # Decisiones, contratos, plan por etapas y esta guía
├── backend/                       # API Java 21 / Spring Boot 4 / PostgreSQL / Flyway
│   ├── pom.xml, mvnw
│   ├── openapi/openapi.yaml       # Contrato HTTP (se amplía con cada etapa)
│   ├── src/main/java/res/restaurante/restaurante/
│   │   ├── acceso/                # Usuarios, personas, sucursales, roles, permisos, sesiones
│   │   ├── catalogo/              # Productos, variantes, precios, proveedores, unidades, recetas
│   │   ├── inventario/            # Lotes, movimientos, reservas, conteos, alertas
│   │   ├── caja/                  # Sesiones de caja, movimientos, gastos, comprobantes, custodia
│   │   ├── ventas/                # Pedidos, cobros, ventas, devoluciones, consumos internos
│   │   ├── reportes/              # Reportes, importación Excel, archivo histórico
│   │   └── config/                # Seguridad JWT, API común, auditoría, paginación, .env
│   └── src/main/resources/
│       ├── application.properties
│       └── db/migration/          # V1 … V12 (Flyway)
│   └── src/test/java/…            # Pruebas unitarias e integración
├── frontend/                      # Monorepo pnpm + Turbo (plantilla Vben Admin 5.x)
│   ├── apps/web-antd/             # Aplicación activa: Vue 3 + Ant Design Vue
│   ├── packages/                  # Paquetes compartidos de la plantilla (@vben/*); no tocar
│   └── internal/                  # Configuración de lint, tsconfig, vite, tailwind; no tocar
├── .env / .env.example            # Configuración local (el real nunca va a Git)
└── .github/, infra/               # CI y despliegue (infra/ está vacío por ahora)
```

## 3. Backend

### 3.1 Capas por dominio

Cada dominio (`acceso`, `catalogo`, `inventario`, `caja`, `ventas`, `reportes`) sigue la misma forma:

| Parte | Responsabilidad | Ejemplo real |
| --- | --- | --- |
| `XController` | Traduce HTTP a llamadas de servicio. Lleva `@PreAuthorize` cuando aplica. | `ventas/VentaController.java` |
| `XService` | Reglas de negocio, transacciones (`@Transactional`), autorización por sucursal, idempotencia. | `ventas/VentaService.java` (`cobrar`, `devolver`) |
| `XDto` | Contratos de entrada y salida, con validación Bean Validation. | `ventas/VentaDto.java` |
| `entidad/` | Entidades JPA con mapeo explícito de columnas. | `ventas/entidad/Venta.java` |
| `repositorio/` | Spring Data JPA; consultas nombradas o `@Query`. | `ventas/repositorio/VentaRepository.java` |

El flujo típico de una escritura es: **controlador → servicio (autoriza, valida, bloquea si hay concurrencia, registra idempotencia) → repositorio → PostgreSQL**, todo en una sola transacción. El resultado vuelve como DTO.

Ejemplo: `POST /api/v1/ventas/sucursales/{idSucursal}/pedidos/{idPedido}/cobrar` llega a `VentaService.cobrar(actor, branch, orderId, request, key)`. Ahí se verifica el permiso `ventas.cobrar`, que la sesión de caja esté abierta, que el total coincida con el servidor, que las reservas sigan vigentes, que el consumo se descuente una sola vez y que el movimiento de caja solo refleje el efectivo.

### 3.2 Endpoints base

| Base | Controlador | Etapa |
| --- | --- | --- |
| `/api/v1/auth` | `AuthController` (login, refresh, logout, cambio de contraseña, administrador inicial) | 1 |
| `/api/v1/acceso` | `AccesoController` (usuarios, roles, permisos, sucursales, excepciones) | 1 |
| `/api/v1/catalogo` | `CatalogoController` (productos, variantes, precios, proveedores, unidades, recetas, fotos) | 2 |
| `/api/v1/inventario` | `InventarioController` (lotes, entradas, mermas, ajustes, conteos, reservas, alertas) | 3 |
| `/api/v1/caja` | `CajaController` (apertura/cierre, movimientos, gastos, comprobantes, custodia, retiros) | 4 |
| `/api/v1/ventas/sucursales/{idSucursal}` | `VentaController` (pedidos, cobro, ventas, devoluciones, consumos internos) | 5–6 |
| `/api/v1/reportes` | `ReportesController` (consultas, exportación, importación) | 7 |

Documentación viva: `/api/v1/openapi` (JSON) y `/api/v1/docs` (Swagger UI). El archivo `backend/openapi/openapi.yaml` es el contrato versionado en el repositorio.

### 3.3 Seguridad y permisos

- **Autenticación:** JWT Bearer sin estado. Token de acceso (15 min por defecto en `.env.example`) y token de refresco rotativo, ambos revocables en base de datos. `JwtAuthenticationFilter` solo acepta tokens de acceso.
- **Permisos:** código estable por acción (`ventas.cobrar`, `caja.abrir`, `inventario.mermas`…) definido en el enum `acceso/Permiso.java`. Un permiso nuevo se añade al enum **y** a una migración que lo asigne a los roles correspondientes.
- **Permisos efectivos** (regla confirmada): `(permisos del rol ∪ concesiones individuales) − revocaciones individuales`. Una revocación individual prevalece.
- **Sucursal:** un usuario opera en la sucursal asignada. Los recursos por sucursal se consultan filtrando por `idSucursal`; un registro ajeno se trata como inexistente (`404`).
- **Verificación en servidor:** `@PreAuthorize("@permisoAutorizacion.tiene('…')")` en controladores y `autorizar(actor, branch, "…")` en servicios. La UI oculta botones, pero no es la barrera de seguridad.
- **Cambios de seguridad:** desactivar usuarios o cambiar permisos invalida sesiones y se registran en `eventos_seguridad`.

### 3.4 Persistencia

- **Flyway** es la única fuente del esquema. `spring.jpa.hibernate.ddl-auto=validate` comprueba el mapeo al arrancar.
- **Migraciones actuales:** V1 acceso/usuarios/roles/permisos · V2 auditoría de asignaciones · V3 catálogos y recetas versionadas · V4 precisión de unidades · V5 inventario persistente y reservas · V6 alertas y conteos · V7 idempotencia de conteos · V8 caja y gastos · V9 reglas de caja por sucursal y reconciliación · V10 ventas y pedidos · V11 devoluciones · V12 reportes, importación y archivo.
- **Convención de identificadores** (plan, sección 2): `Long idXxx` por entidad, columnas `id_xxx`, claves foráneas con el mismo nombre que la clave referenciada.
- **Precisión** (`docs/contratos-tecnicos-etapa-0.md`): dinero en BOB con dos decimales y `BigDecimal`; cantidades con hasta 6 decimales, con escala validada por unidad (las unidades enteras rechazan fracciones); redondeo `HALF_UP` solo al total.
- **Tiempo:** instantes en UTC; jornada comercial en `America/La_Paz`. Una caja puede cruzar medianoche; la jornada termina al cerrarla.
- **Auditoría:** las entidades que la necesiten extienden `AuditableEntity` (fechas y usuario que creó/actualizó).
- **Concurrencia:** invariantes críticas también en PostgreSQL (índices únicos parciales, p. ej. una sola caja abierta por sucursal) y bloqueos en servicio (`bloquearIdempotencia`, advisory locks por sucursal y artículo).

### 3.5 Idempotencia

Operaciones que no deben repetir efectos (cobro, devolución, gasto, apertura/cierre, movimientos de inventario) reciben `Idempotency-Key` (1–128 caracteres, según el contrato). El ámbito es usuario + sucursal + operación, y se guarda una huella SHA-256 del contenido canónico.

- Misma clave y misma huella: se devuelve el resultado original, sin repetir efectos.
- Misma clave, contenido distinto: `409`.
- Clave en proceso: `409` o `423` con código estable.

Estado real: cada dominio implementa esta lógica por su cuenta (`CajaService`, `VentaService`, `InventarioService`). Hay una inconsistencia conocida: el contrato fija el máximo en 128 caracteres y `CajaService.clave()` lo fija en 100. Ver §8.

### 3.6 Errores y paginación

- Errores: `ProblemDetail` con `timestamp`, `status`, `code`, `message`, `path` y `fieldErrors` en validaciones. Códigos HTTP: 400, 401, 403, 404, 409, 500.
- Paginación: `page` desde 0, `size` entre 1 y 100 (por defecto 20). Respuesta `PaginaRespuesta` con `contenido`, `pagina`, `tamano`, `totalElementos`, `totalPaginas`, `primera`, `ultima`. Ordenamientos solo por campos explícitos.

## 4. Frontend

- **Base:** Vben Admin 5.x (Vue 3, Vite, TypeScript, Turbo, pnpm workspace). Solo `apps/web-antd` es la aplicación del restaurante.
- **Capas dentro de `apps/web-antd/src`:**
  - `api/restaurante/*.ts`: funciones tipadas por módulo; usan `requestClient` de `#/api/request`.
  - `api/request.ts` y `api/core/`: cliente HTTP de la plantilla (token, errores).
  - `utils/errores.ts`: convierte `problem+json` en mensajes para el usuario. `utils/restaurante.ts`: formatos y helpers del dominio.
  - `store/sesion.ts`: sesión, permisos efectivos y sucursal.
  - `router/routes/modules/restaurante.ts`: rutas del módulo.
  - `views/restaurante/`: pantallas `administracion/{roles,sucursales,usuarios}`, `catalogo/{categorias,productos,proveedores,unidades}`, `caja`, `inicio`, `inventario`, `reportes`, `ventas`.
  - `views/_core/authentication/`: inicio de sesión, `initial-setup.vue` (administrador inicial) y `cambiar-password.vue`.
- **Pruebas actuales:** `api/__tests__`, `store/__tests__`, `utils/__tests__` (15 pruebas Vitest pasan).
- **Pendiente:** pantallas de recetas, inventario por lotes, reservas, conteos, devoluciones y reportes completos. La integración frontend es la etapa 8.

## 5. Build, pruebas y verificación

Comandos verificados en esta revisión:

| Comando | Resultado en la revisión |
| --- | --- |
| `./backend/mvnw -o -q -f backend/pom.xml -DskipTests compile` | OK (Java 21.0.13) |
| `cd frontend && pnpm exec vitest run --dom apps/web-antd/src` | 3 archivos, 15 pruebas OK |
| `cd frontend && pnpm --filter @vben/web-antd typecheck` | 0 errores |

No ejecutadas en esta revisión: pruebas de backend (`mvnw test`). Requieren PostgreSQL con la configuración de `.env`, y las pruebas de integración usan esa base, así que podrían dejar datos. Para ejecutarlas, conviene una base de pruebas separada (ver §8).

Otros comandos del proyecto: `pnpm dev:antd`, `pnpm build:antd`, `pnpm lint`, `pnpm format`, `pnpm check` (circular, dependencias, tipos, cspell). Siguen la configuración de `frontend/package.json`.

## 6. Estado de las etapas

Según `plan-implementacion-por-etapas.md`:

| Etapa | Contenido | Estado declarado |
| --- | --- | --- |
| 0 | Fundamentos y contrato | Cerrada |
| 1 | Usuarios, sucursales, roles, permisos | Cerrada |
| 2 | Catálogos y recetas versionadas | Cerrada (falta pregunta 12) |
| 3 | Inventario persistente y preparación | Completada y auditada |
| 4 | Caja y gastos | Implementada y auditada |
| 5 | Venta completa y consumos | Implementada; falta demostración operativa del hito A |
| 6 | Devoluciones y correcciones | Implementada |
| 7 | Reportes e importación | En implementación |
| 8 | Integración frontend y validación operativa | En curso sin commitear |
| 9 | Puesta en marcha | Pendiente |

## 7. Cómo seguir construyendo

**Agregar un endpoint en un dominio existente**
1. Lee el controlador y servicio del dominio más parecido.
2. Define el permiso en `Permiso` (si es nuevo) y su migración de asignación.
3. Añade DTO, método de servicio con `@Transactional`, filtro por sucursal, y `Idempotency-Key` si escribe.
4. Documenta en `openapi.yaml`: validación, errores, paginación y permiso.
5. Prueba: unitaria para reglas puras; integración para flujo con base.
Procedimiento completo: skill `restaurante-backend-modulo`.

**Cambiar el esquema**
Nueva migración `V<n+1>__descripcion.sql`, nunca editar las existentes. Skill `restaurante-migraciones-flyway`.

**Agregar una pantalla**
Llamada en `api/restaurante/`, vista en `views/restaurante/<modulo>/index.vue`, ruta en `router/routes/modules/restaurante.ts`, permisos para ocultar acciones, pruebas de utilidades. Skill `restaurante-frontend-vben`.

**Avanzar una etapa**
Sigue la sección 5 del plan: entregables, criterios de cierre y validación contra PostgreSQL antes de marcarla como completada. Skill `restaurante-etapas`.

**Antes de cerrar cualquier cambio**
Skill `restaurante-verificacion`: qué comandos ejecutar según los archivos tocados y cómo reportar el resultado.

## 8. Deuda técnica y datos inconsistentes conocidos

1. **Frontend en el commit equivocado.** El HEAD (`a62216e`, "Front del proyecto") contiene código de otro proyecto (jurados, rúbricas, paquete `com.example.proyecto`). El frontend del restaurante está sin commitear: 135 archivos eliminados del HEAD y 16 archivos nuevos. Conviene separar y commitear el trabajo real antes de continuar.
2. **Migración V1 modificada sin commitear.** Si ya se aplicó en alguna base, Flyway fallará por checksum. Confirmar en `flyway_schema_history` antes de cualquier cambio.
3. **Límite de `Idempotency-Key` inconsistente.** Contrato: 128 caracteres. `CajaService.clave()`: 100. Unificar en un solo helper.
4. **Idempotencia duplicada por dominio.** Cada servicio tiene su propia lógica de replay. Consolidar cuando haya tiempo, sin cambiar el comportamiento observable.
5. **Documentación desactualizada.** `backend/README.md` menciona una migración `V13` y un `.env.produccion.example` que no existen. El plan dice que no se observó `frontend/`, lo cual ya no es cierto.
6. **Nombres mezclados.** `VentaService` usa `actor`, `branch`, `request`, `key` en inglés, mientras el resto del dominio usa español. No copiar esa mezcla en código nuevo.
7. **Pruebas de integración sobre la base del `.env`.** Recomendación: una base `restaurante_test` separada, configurada con un perfil de pruebas, para que la suite no toque datos de desarrollo.
8. **Archivos generados versionados.** `backend/target/` y `apps/web-antd/node_modules/.vite/` están en Git aunque deberían ignorarse.
9. **Hooks.** `frontend/lefthook.yml` ejecuta oxlint, oxfmt, eslint, stylelint y type-check en pre-commit. Revisar si se instala con `pnpm install` (`prepare`).
