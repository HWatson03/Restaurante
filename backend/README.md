# Backend

API REST con Java 21, Spring Boot y PostgreSQL.

## Configuración local

Al iniciar, la aplicación busca `.env` desde el directorio actual hacia sus directorios padre y lo carga como configuración prioritaria de Spring. Así puede ejecutarse desde la raíz o desde `backend/`, sin exportar variables del sistema. Copia `.env.example` a `.env` en la raíz y completa sus valores.

Para producción, copia `.env.produccion.example` como `.env.produccion`, completa sus secretos y selecciona ese archivo al arrancar:

```bash
./backend/mvnw -f backend/pom.xml spring-boot:run
```

Para ejecutar el JAR desde la raíz:

```bash
java -jar backend/target/restaurante-0.0.1-SNAPSHOT.jar
```

El mismo `.env` se utiliza en desarrollo. Para producción, sustituye el archivo por uno protegido del despliegue; nunca lo versionas. Las propiedades explícitas de arranque pueden sobrescribir valores del archivo.

`JWT_SECRET` es obligatorio y debe ser un secreto aleatorio de al menos 32 bytes. No reutilices secretos de otros proyectos ni lo guardes en Git. La base de datos debe existir antes de iniciar. Flyway aplica las migraciones SQL de `src/main/resources/db/migration` al arrancar y Hibernate valida después el esquema con `ddl-auto=validate`. Nombra las migraciones `V1__descripcion.sql`, `V2__descripcion.sql`, etc.; allí puedes crear tablas, funciones y triggers de PostgreSQL.

## Seguridad y acceso

- JWT Bearer sin estado, con tokens de acceso y refresco separados.
- `JwtService` genera y valida los tokens; el filtro solo acepta tokens de acceso para autenticar solicitudes.
- Login, renovación rotativa, cierre de sesión, cambio de contraseña y creación única del administrador inicial se exponen en `/api/v1/auth`.
- Cada usuario de acceso se relaciona con una persona; una persona puede tener varias cuentas. La migración Flyway `V13` conserva los nombres de cuentas existentes y separa sus datos personales. Los flujos de alta reciben `persona` aparte de `nombreUsuario` y contraseña.
- Las demás rutas requieren autenticación; la actividad, expiración y revocación de sesión se verifican contra persistencia.
- La API `/api/v1/acceso` administra usuarios, roles, permisos, sucursales y excepciones individuales; las consultas de usuarios y permisos se acotan a sucursal.
- La API `/api/v1/catalogo` administra productos por sucursal, variantes, precios por canal con historial, proveedores, unidades, equivalencias, disponibilidad agotada, políticas de devolución y recetas versionadas. La pregunta 12 sigue sin configuraciones de extras o sustituciones.
- La API `/api/v1/inventario` administra lotes FEFO, stock inicial de una sola vez, entradas, mermas, ajustes, conteos físicos con pausa por artículo, reservas con vencimiento, alertas de stock/vencimiento y consumo de recetas versionadas durante preparación. Toda operación usa unidad base del insumo y autorización por sucursal.
- Las fotos de productos aceptan JPEG/PNG hasta 5 MB. Se validan como imagen decodificable, se almacenan en PostgreSQL y solo se sirven por la ruta autenticada del catálogo.
- Desactivar usuarios y cambiar permisos invalida sesiones. Los cambios de seguridad quedan en `eventos_seguridad`.
- Las pruebas usan PostgreSQL configurado en `.env`: `mvn -f backend/pom.xml test`.
- BCrypt queda disponible como `PasswordEncoder`.
- Los errores HTTP siguen `application/problem+json`; OpenAPI se sirve en `/api/v1/openapi` y Swagger UI en `/api/v1/docs`.

## Configuración y paginación

La configuración Spring se mantiene en un solo `application.properties`. Los valores específicos de cada entorno se entregan mediante el `.env` elegido al arrancar; usa `.env.example` como plantilla y no incluyas secretos en Git. La API limita listados a 100 elementos por página (por defecto 20). Contratos técnicos base, precisión e idempotencia están documentados en `docs/contratos-tecnicos-etapa-0.md`.

## Auditoría

Las entidades persistentes que necesiten trazabilidad pueden extender `AuditableEntity` para guardar `fecha_creacion`, `id_creado_por`, `fecha_actualizacion` e `id_actualizado_por`. Las fechas son instantes UTC; el usuario se obtiene del principal JWT y queda vacío en procesos anónimos o inicializadores.

## Logs

Spring Boot escribe a consola y a un archivo rotativo (`logs/restaurante.log` por defecto). Configura `APP_LOG_DIR` para cambiar la ubicación. La rotación conserva hasta 30 archivos rotados, de 10 MB máximo cada uno, con tope aproximado total de 300 MB. No registres contraseñas, JWT, secretos ni datos de pago.

## CORS y un solo puerto

Cuando frontend y API se sirvan desde el mismo origen no hace falta habilitar CORS. `CORS_ALLOWED_ORIGINS` permite autorizar explícitamente el origen del servidor de desarrollo cuando sea distinto. No se admiten credenciales de cookies en CORS; el diseño actual prevé Bearer JWT.
# Backend Yaps Restaurante

## Requisitos

- Java 21
- PostgreSQL compatible con Flyway

## Configuración local

Copiar el `.env.example` de la raíz a `.env` y completar su configuración local. El backend busca ese archivo desde el directorio de ejecución hacia sus directorios padre; no hace falta exportar variables del sistema:

| Variable | Uso | Valor local de ejemplo |
| --- | --- | --- |
| `DB_URL` | URL JDBC PostgreSQL | `jdbc:postgresql://localhost:5432/restaurante` |
| `DB_USERNAME` | Usuario de base de datos | `restaurante` |
| `DB_PASSWORD` | Contraseña de base | definida localmente |
| `JWT_SECRET` | Secreto aleatorio HMAC de al menos 32 bytes | generado localmente |
| `APP_LOG_DIR` | Directorio de logs | `logs` |
| `CORS_ALLOWED_ORIGINS` | Orígenes permitidos para desarrollo separado | vacío para mismo origen |

`spring.jpa.hibernate.ddl-auto=validate` mantiene el esquema bajo control de Flyway. Una base nueva se crea vacía; al iniciar la aplicación, Flyway aplica las migraciones y Hibernate valida el mapeo.

```sh
mvn -f backend/pom.xml spring-boot:run
```

La API usa `/api/v1`; el contrato OpenAPI se mantiene en `openapi/openapi.yaml` y se amplía junto con cada etapa.

## Contratos transversales

- Errores REST: `timestamp`, `status`, `code`, `message`, `path` y `fieldErrors`.
- Paginación: parámetros cero-based `page` y `size`, tamaño predeterminado 20 y máximo 100. Las respuestas paginadas usan `PaginaRespuesta`.
- Instantes almacenados en UTC; jornada comercial en `America/La_Paz`.
- Importes y cantidades en el dominio se representan mediante `BigDecimal`, nunca `float` o `double`.

## Idempotencia para operaciones de escritura

Las operaciones que producen movimientos o confirmaciones irrepetibles (por ejemplo, cobros, devoluciones, gastos y ajustes de inventario) deben recibir `Idempotency-Key` del cliente. Su ámbito es usuario autenticado + sucursal efectiva + operación. Se almacena también una huella del contenido normalizado y el resultado confirmado.

- Misma clave y misma huella: devolver el resultado original, sin repetir efectos.
- Misma clave y contenido distinto: responder `409 idempotency_key_reused`.
- Una operación en curso con esa clave: responder `409 operation_in_progress` o esperar su resultado; nunca ejecutar en paralelo.
- Guardar la clave, huella y resultado en la misma transacción que la operación de negocio. Restricción única en base de datos para resolver carreras.
- Retener registros de idempotencia mientras la operación pueda ser reintentada o consultada; no permitir su reutilización tras expirar la respuesta.

La persistencia ejecutable de idempotencia se implementa con los primeros comandos de negocio; esta etapa establece la política y el contrato.
