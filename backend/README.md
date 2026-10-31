# Backend

API REST con Java 21, Spring Boot y PostgreSQL.

## Configuración local

La aplicación lee configuración desde variables de entorno. `.env.example` en la raíz es una plantilla; Spring Boot no carga archivos `.env` automáticamente. Exporta las variables antes de ejecutar `./mvnw spring-boot:run`, o configura el IDE para cargarlas.

`JWT_SECRET` es obligatorio y debe ser un secreto aleatorio de al menos 32 bytes. No reutilices secretos de otros proyectos ni lo guardes en Git. La base de datos debe existir antes de iniciar. El esquema está configurado con `ddl-auto=validate`; las migraciones versionadas se incorporarán antes de crear entidades de negocio.

## Seguridad preparada

- JWT Bearer sin estado, con tokens de acceso y refresco separados.
- `JwtService` genera y valida los tokens; el filtro solo acepta tokens de acceso para autenticar solicitudes.
- Las rutas `/api/v1/auth/**` están permitidas para que allí se implemente el inicio/renovación de sesión.
- Las demás rutas requieren autenticación. Los roles se exponen como `ROLE_<rol>` para autorización posterior.
- BCrypt queda disponible como `PasswordEncoder`.
- No se implementaron todavía usuarios, login, renovación, cierre de sesión ni política de roles; dependen de las respuestas de alcance.

## Auditoría

Las entidades persistentes que necesiten trazabilidad pueden extender `AuditableEntity` para guardar `created_at`, `created_by`, `updated_at` y `updated_by`. Las fechas son instantes UTC; el usuario se obtiene del principal JWT y queda vacío en procesos anónimos o inicializadores.

## Logs

Spring Boot escribe a consola y a un archivo rotativo (`logs/restaurante.log` por defecto). Configura `APP_LOG_DIR` para cambiar la ubicación. La rotación conserva hasta 30 archivos rotados, de 10 MB máximo cada uno, con tope aproximado total de 300 MB. No registres contraseñas, JWT, secretos ni datos de pago.

## CORS y un solo puerto

Cuando frontend y API se sirvan desde el mismo origen no hace falta habilitar CORS. `CORS_ALLOWED_ORIGINS` permite autorizar explícitamente el origen del servidor de desarrollo cuando sea distinto. No se admiten credenciales de cookies en CORS; el diseño actual prevé Bearer JWT.
