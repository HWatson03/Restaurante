---
name: restaurante-backend-modulo
description: "Implementar o cambiar código del backend Spring Boot del restaurante dentro de un dominio existente (acceso, catalogo, inventario, caja, ventas, reportes): entidades, servicios, controladores, DTOs, JWT, suplantación, permisos efectivos, sucursal, idempotencia y OpenAPI. Usar cuando se toque backend/src/main/java."
---

# Backend de dominio del restaurante

Consulta `backend/src/main/java/res/restaurante/restaurante/ventas/VentaService.java` y la sección aplicable de `docs/plan-implementacion-por-etapas.md`.

Usa esta skill para cualquier cambio en `backend/src/main/java/res/restaurante/restaurante/`. Lee `AGENTS.md` (líneas rojas) si aún no lo hiciste.

## 1. Antes de escribir código

1. Abre el controlador y el servicio del dominio más parecido. Copia su forma, nombres y estilo de excepciones.
2. Busca el permiso que aplica en `acceso/Permiso.java`. Si no existe, es un cambio de esquema y de permisos: sigue también la skill `restaurante-base-datos`.
3. Revisa `docs/plan-implementacion-por-etapas.md` (sección 3, reglas del dominio) para confirmar la regla de negocio. Si no está escrita, pregunta.

## 2. Capas (no mezclarlas)

| Archivo | Hace | No hace |
| --- | --- | --- |
| `XController` | Mapea HTTP, valida entrada con `@Valid`, anota `@PreAuthorize`, devuelve DTO | Reglas de negocio, acceso directo a repositorios |
| `XService` | Reglas, `@Transactional`, autorización por sucursal, bloqueos, idempotencia | Conocer detalles HTTP (salvo `ResponseStatusException`) |
| `XDto` | Entrada y salida | Lógica |
| `entidad/*` | Mapeo JPA | Reglas de negocio complejas |
| `repositorio/*` | Consultas Spring Data | Lógica de negocio |

## 3. Reglas que siempre aplican

- Declara cada consulta personalizada en el repositorio con SQL nativo de PostgreSQL (`@Query(value = ..., nativeQuery = true)` y `@Param`, o JDBC parametrizado). Conserva el CRUD heredado. Prohibidos JPQL, HQL y consultas derivadas del nombre. Usa `FOR UPDATE` para bloqueos de escritura, `@Modifying` para DML anotado y `countQuery` con los mismos filtros para páginas. Revisa la semántica de nulos, orden y límites.

- **Identificadores:** `private Long idXxx` y `@Column(name = "id_xxx")`. Las FK con `@JoinColumn(name = "id_...")` con el mismo nombre que la clave referenciada. Nunca `id` genérico.
- **Dinero y cantidades:** `BigDecimal`. Escala y redondeo explícitos. Nunca `double` ni `float`.
- **Sucursal:** toda consulta o escritura por sucursal filtra por la sucursal de la ruta. Ejemplo existente: `.filter(d -> d.getIdSucursal().equals(branch))`. Si no coincide, `404`.
- **Permiso:** `autorizar(actor, branch, "dominio.accion")` en servicio, o `@PreAuthorize` en el controlador, nunca ambos sin motivo. Sin permiso efectivo, `403`.
- **Errores:** lanza `ResponseStatusException` con el estado correcto: `400` entrada inválida, `401`, `403`, `404` no encontrado, `409` conflicto o duplicado. No captures `Exception` genérica ni devuelvas mensajes con SQL.
- **Tiempo:** `Instant` en UTC. La jornada usa `America/La_Paz`.
- **Paginación:** `page` desde 0, `size` 1–100 (por defecto 20). Respuesta `PaginaRespuesta`. Solo ordenamiento por campos explícitos.
- **Escrituras confirmadas** (cobro, devolución, gasto, apertura/cierre, movimientos): reciben `Idempotency-Key`. Reutiliza el helper de `config/api/IdempotenciaApi.java` y el patrón de `VentaService.cobrar` o `CajaService`. No inventes un mecanismo nuevo. Limita la clave a 128 caracteres, según el contrato.
- **Concurrencia:** si la operación compite con otras por el mismo recurso, usa el bloqueo existente del dominio (p. ej. `bloquearIdempotencia`, bloqueos por sucursal) y la restricción de PostgreSQL correspondiente.
- **Historia:** no borres ni edites registros confirmados. Corrige con movimientos compensatorios vinculados.
- **Logs:** nunca registres contraseñas, tokens, `JWT_SECRET` ni datos de pago.

### Cambios de acceso

Sigue el principal desde PermisoAutorizacion hasta AccesoService.permisos y AccesoRepository.permisosEfectivos. Contrasta rol, concesiones y denegaciones vigentes para la sucursal. La denegación prevalece. Revisa la petición siguiente a una revocación, el último administrador y la atribución del actor en JwtSuplantacionTest. Distingue falta de permiso (403) de recurso ajeno (404).

## 4. Nombres y estilo

- Dominio en español (`SesionCaja`, `RetiroPropietario`, `pedidos_borrador`). Mantén el idioma del archivo que editas.
- No añadas nombres en inglés nuevos (`actor`, `branch`) en un archivo que usa español. Si el archivo ya los usa, respeta el archivo sin extender la mezcla.
- Respeta el estilo de formato del archivo (Lombok o getters explícitos según el dominio).

## 5. OpenAPI

Cada endpoint nuevo o modificado se documenta en `backend/openapi/openapi.yaml`: parámetros, validación, códigos de error (`problem+json`), paginación si aplica, permiso requerido y la cabecera `Idempotency-Key` si escribe.

## 6. Pruebas

- Regla de negocio sin base de datos: prueba unitaria `XxxTest.java` (p. ej. `CajaRulesTest`).
- Flujo con base, concurrencia o idempotencia: `XxxEtapaNIntegrationTest.java`, en `backend/src/test/java/res/restaurante/restaurante/<dominio>/`.
- Las pruebas de integración usan la base del `.env`. Advierte al usuario que pueden escribir datos.
- Añade al menos: caso exitoso, permiso denegado, sucursal ajena (404), entrada inválida (400), y reintento con la misma clave si escribe.

## 7. Checklist antes de terminar

- [ ] Sigue el patrón del dominio vecino.
- [ ] `Long idXxx` y columnas `id_xxx` en todo lo nuevo.
- [ ] Permiso verificado en servidor y filtro por sucursal.
- [ ] Errores con `ResponseStatusException`; sin datos internos.
- [ ] Dinero y cantidades en `BigDecimal`.
- [ ] Migración nueva si hay cambio de esquema (skill `restaurante-base-datos`).
- [ ] OpenAPI actualizado.
- [ ] Compilación manual del usuario: `./backend/mvnw -o -q -f backend/pom.xml -DskipTests compile`.
- [ ] Pruebas propuestas o añadidas y ejecución pendiente del usuario.

## Control de salida

Un fallo tras registrar el pago debe deshacer también la salida de inventario. Distingue evidencia observada y verificaciones pendientes.
