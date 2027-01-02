# Restaurante (Yaps) — reglas para agentes de código

Este archivo lo leen todos los agentes (opencode, Claude Code, etc.) al inicio de cada sesión. Mantenerlo corto: los procedimientos detallados están en las skills de `.agents/skills/` y la explicación de arquitectura en `docs/guia-arquitectura-y-desarrollo.md`.

## 1. Antes de tocar nada

1. Lee `docs/guia-arquitectura-y-desarrollo.md` si no conoces el módulo que vas a cambiar.
2. Identifica la etapa y las decisiones aplicables en `docs/plan-implementacion-por-etapas.md` (sección 3 reglas, sección 5 etapas). Si un documento histórico contradice el plan consolidado, gana el plan.
3. Busca el patrón existente en el dominio más parecido y **cópialo**. No inventes arquitectura nueva.
4. Revisa `git status` antes de editar: el árbol tiene cambios sin commitear de otras tareas (ver §7). No revertas, borres ni formatees archivos que no son parte de tu tarea.

## 2. Líneas rojas (no negociables)

- **Migraciones Flyway:** nunca edites una migración existente. Cada cambio de esquema es una migración nueva con el siguiente número libre. Ver skill `restaurante-base-datos`.
- **Consultas:** todas las consultas personalizadas deben declarar SQL nativo de PostgreSQL en repositorios (`@Query(value = ..., nativeQuery = true)` o JDBC). Se permite el CRUD heredado de Spring Data. Prohibidos JPQL, HQL y consultas derivadas del nombre del método. Usa parámetros nombrados con `@Param` en consultas anotadas.
- **Esquema solo por Flyway:** prohibido `ddl-auto` distinto de `validate` y crear tablas desde JPA.
- **Dinero y cantidades:** `BigDecimal` siempre. Nunca `float` ni `double`. Redondeo `HALF_UP` solo en el total de línea o venta.
- **Identificadores:** entidades con `Long idXxx` específico (`idSucursal`, `idVenta`), nunca un campo genérico `id`. Columnas `snake_case` con prefijo `id_` y mapeo explícito con `@Column(name = ...)` / `@JoinColumn(name = ...)`.
- **Autorización en servidor:** cada operación comprueba permiso (`acceso/Permiso`) **y** sucursal. Sin concesión efectiva, se deniega. Un registro de otra sucursal se trata como inexistente.
- **Historia inmutable:** no borres ni edites hechos confirmados para corregir saldos. Las correcciones son movimientos compensatorios vinculados al original.
- **Errores:** `application/problem+json` (RFC 9457) mediante `ResponseStatusException` y `ApiExceptionHandler`. Nunca exponer stack traces, SQL, nombres de tablas ni secretos.
- **Escrituras confirmadas** (venta, pago, devolución, gasto, apertura/cierre, movimientos de inventario): exigen `Idempotency-Key`. Reutiliza el mecanismo existente; no crees uno paralelo.
- **Secretos:** no commitear `.env` ni credenciales, no loggear contraseñas, JWT, `JWT_SECRET` ni datos de pago. Un cambio de configuración se refleja en `.env.example`.
- **Git:** nada de `commit`, `push`, creación de ramas remotas ni PRs sin orden explícita del usuario en el mensaje en curso. Una autorización anterior no sirve para la siguiente. Tampoco `stash`, `reset --hard`, `checkout --` ni `clean`. Deja los cambios en el árbol de trabajo y reporta qué quedó modificado.

## 3. Líneas rojas de alcance

- No inventes reglas de negocio. Pendiente explícito: pregunta 12 (combinaciones, extras, sustituciones e incompatibilidades de platos). No inventes cantidades de recetas, rendimientos ni conversiones a porciones.
- No cambies contratos públicos de la API (rutas, códigos de error, forma de respuesta) sin decirlo y actualizar `backend/openapi/openapi.yaml`.
- No renombres paquetes, clases de dominio ni tablas existentes “para ordenar”.
- No añadas dependencias (Maven o pnpm) sin pedirlo.
- Frontend: trabaja en `frontend/apps/web-antd`. No modifiques `frontend/packages/@core`, `frontend/internal` ni la plantilla base salvo que la tarea lo pida.
- No edites artefactos generados: `backend/target/`, `target/`, `apps/web-antd/node_modules/`, `logs/`.

## 4. Cuándo parar y preguntar

Pregunta antes de seguir cuando:

- Antes de implementar, cuando el plan de la sección 5 aún no tiene aprobación del usuario. Con el plan aprobado, sigue hasta terminar sin preguntar lo que ya está decidido.
- La decisión de negocio no está en `docs/` (la respuesta cambiaría la implementación).
- El cambio alteraría una migración ya aplicada o un contrato de API existente.
- Vas a tocar un archivo con cambios sin commitear que no son tuyos.
- Una verificación falla y la causa no está clara: informa, no “arregles” la prueba para que pase.

Si solo hay una parte bloqueada, termina el resto y di qué quedó pendiente.

## 5. Flujo de trabajo

1. **Plan primero, aprobación después (obligatorio para todos los agentes).** Antes de editar ningún archivo, propón un plan corto: archivos a tocar, migración (si aplica), permisos nuevos, tests, endpoints en OpenAPI, y qué no vas a tocar. Si algo no está claro, pregunta primero. Después **espera la aprobación explícita del usuario** en su mensaje; no sigas con la implementación por tu cuenta, aunque el plan parezca obvio. Una aprobación de un plan anterior no cubre un plan nuevo. Este paso no se omite porque la tarea sea pequeña o el usuario haya pedido "hazlo" en otra ocasión.
2. Implementa siguiendo la skill del área:
   - Backend de dominio → `restaurante-backend-modulo`
   - Esquema → `restaurante-base-datos`
   - Frontend → `restaurante-frontend-vben`
   - Contrato entre cliente y servidor → `restaurante-integracion-api`
3. Revisa el diff para identificar regresiones, errores de permisos y casos sin cobertura, respetando la sección 6: las pruebas, lint, comprobaciones automáticas, compilación y arranque los ejecuta el usuario.
4. Reporta: qué cambió, qué comandos ejecutaste con su resultado real, y qué quedó pendiente de verificación por el usuario. Los comandos de pruebas, lint, comprobaciones de Git, typecheck, compilación, build y arranque van en un bloque aparte "Para que lo ejecutes tú".

## 6. Comandos de verificación y construcción

**Regla de ejecución para todos los agentes (opencode, Claude Code, Codex, etc.):**

- El usuario ejecuta **manualmente todas las pruebas, lint, comprobaciones automáticas de Git, typecheck, compilación y build**, y levanta el backend y el frontend. El agente **no ejecuta pruebas de ningún tipo**, ni siquiera unitarias acotadas, ni lint, ni `git diff --check` o comprobaciones equivalentes. Esto incluye `vitest`, `eslint`, `pnpm lint`, pruebas Maven y cualquier script que ejecute estas verificaciones.
- El agente tampoco ejecuta `pnpm --filter @vben/web-antd typecheck`, `vue-tsc`, `pnpm build:antd`, `pnpm dev:antd`, `./backend/mvnw ... compile`, `./backend/mvnw ... spring-boot:run`, `scripts/verificar.sh` ni ningún comando que arranque un servidor (Vite, Spring Boot, `vite preview`) o que deje procesos en segundo plano.
- El agente puede leer y revisar código y consultar `git status` y `git diff` para identificar y preservar cambios existentes; esto no autoriza ejecutar verificaciones automáticas. No lanza verificaciones como paso final ni para comprobar una edición de documentación. Esta regla prevalece sobre cualquier skill que indique ejecutar pruebas o lint.
- En el reporte final, el agente lista explícitamente bajo **"Para que lo ejecutes tú"** los comandos aplicables que el usuario debe correr (pruebas, lint, comprobaciones de Git, typecheck, compilación, build y arranque) y los archivos a revisar. No los presenta como verificados.
- Si una tarea no puede darse por buena sin compilar, se dice así en la primera frase del reporte; no se inventa un resultado.

Los comandos de pruebas, lint, comprobación, construcción y arranque que siguen son una referencia para que los ejecute el usuario, no una autorización para el agente. Desde la raíz del repositorio (backend) y desde `frontend/` (frontend). Requisitos: Java 21; Node `^22.18` o `^24`; pnpm `>=11` (el proyecto exige pnpm, no npm).

Backend:

- Compilar sin base de datos: `./backend/mvnw -o -q -f backend/pom.xml -DskipTests compile`
- Pruebas (requieren PostgreSQL y `.env` local): `./backend/mvnw -f backend/pom.xml test`
- Prueba concreta: `./backend/mvnw -f backend/pom.xml -Dtest=VentaEtapa5IntegrationTest test`
- Arrancar API: `./backend/mvnw -f backend/pom.xml spring-boot:run`

Scripts (`scripts/`):

- `scripts/verificar.sh [backend|frontend|todo]`: compilación y pruebas sin base de datos, con resumen y código de salida.
- `scripts/db/estado.sh`: conexión y migraciones aplicadas frente a las del repositorio (solo lectura).
- `scripts/db/psql.sh -Atc "select ..."`: consulta contra la base del `.env`. Las credenciales se leen de `.env`; no las pegues en el chat ni en archivos.
- `scripts/db/backup.sh`: respaldo en `backups/` (ignorado por Git).
- `scripts/db/crear-base-pruebas.sh`: crea `restaurante_test` para no probar sobre datos de desarrollo.

Acceso a la base para agentes: el servidor MCP `restaurante_db` (opencode) y `restaurante-db` (`.mcp.json`) usa `scripts/db/mcp-postgres.sh`. Las consultas son de lectura; las escrituras, la carga de CSV y la gestión de conexiones piden confirmación o están denegadas en `opencode.json`.

**La estructura real del sistema está en la base de datos.** Antes de confiar en un documento sobre tablas, columnas, estados o restricciones, consúltala con el MCP: en Claude Code, perfil `restaurante-db (env)`, base `restaurante`, con `postgres_mcp_db_context` (objectType `tables`) o `information_schema`. Si la documentación contradice la base, gana la base y se corrige la documentación. Las tablas de caja son `sesiones_caja`, `movimientos_caja`, `custodias_efectivo`, `retiros_propietario`, `gastos` y `comprobantes_gasto`; las de venta son `ventas`, `pagos_venta` y `pedidos_borrador`.

Frontend:

- Instalar: `pnpm install`
- Desarrollo: `pnpm dev:antd`
- Typecheck: `pnpm --filter @vben/web-antd typecheck`
- Pruebas unitarias: `pnpm exec vitest run --dom apps/web-antd/src` (o un archivo concreto)
- Lint y formato: `pnpm lint`, `pnpm format`
- Build: `pnpm build:antd`

## 7. Skills compartidas y herramientas

La fuente única es `.agents/skills/<nombre>/SKILL.md`. Claude Code y OpenCode tienen enlaces relativos. Si el cliente no descubre skills, abre el archivo correspondiente directamente. Consulta `docs/agentes-y-mcp.md` para configuración, validación y límites.

- Para varias capas usa `restaurante-feature-integral`. En una sola capa sigue la sección 5.
- Para reglas de negocio consulta el plan consolidado y el servicio del dominio afectado.
- Para preparar mensajes de commit, crear commits o subir cambios al remoto usa `restaurante-git`. Respeta el alcance autorizado en el mensaje actual.
- Para incidentes o conciliaciones en lectura usa `restaurante-diagnostico-incidentes`. Para revisar un diff usa `restaurante-feature-integral`.
- Verifica el estado actual con Git y Flyway. No asumas que un archivo sigue modificado o que una migración está libre por informes anteriores. Conserva los cambios ajenos y los archivos generados.

## 8. Convenciones de código y commits

- Nombres de dominio en español, como el código alrededor. Sigue el estilo del archivo que editas.
- Commits: Conventional Commits en español o inglés, según el historial reciente del archivo: `feat:`, `fix:`, `docs:`, `refactor:`, `test:`, `chore:`.
- PRs: explicar el cambio visible, listar comandos de verificación y señalar migraciones o cambios de configuración.
