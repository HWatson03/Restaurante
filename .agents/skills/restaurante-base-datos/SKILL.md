---
name: restaurante-base-datos
description: "Inspeccionar PostgreSQL por MCP, contrastar el historial Flyway y preparar migraciones SQL nuevas para Yaps."
---

# PostgreSQL y Flyway

Consulta `scripts/db/psql.sh` y la sección aplicable de `docs/plan-implementacion-por-etapas.md`.

## Elegir el procedimiento
- Para cambiar el esquema o registrar permisos, sigue [Migraciones Flyway](references/flyway.md). El usuario aplica las migraciones.
- Verificar el estado de migraciones (`flyway_schema_history`).
- Comprobar datos de una sesión de caja, venta, inventario o usuario.
- Contrastar una afirmación del código con datos reales.

## Consultas en la aplicación
Las consultas personalizadas de los repositorios requieren SQL nativo de PostgreSQL con parámetros enlazados mediante `@Query(nativeQuery = true)` y `@Param` o JDBC. Se conserva el CRUD heredado. No usar consultas derivadas, JPQL ni HQL. Contrasta tablas, columnas y nulabilidad con la base activa antes de redactar el SQL.

## Consultas de lectura
Confirma current_database() y usa el connectionId devuelto. Una conexión fallida no equivale a cero filas.
1. **MCP `restaurante-db`** (definido en `.mcp.json` y `opencode.json`, lanzado por `scripts/db/mcp-postgres.sh`). Flujo:
   - `postgres_mcp_list_connection_profiles` → usar el perfil `restaurante-db (env)`.
   - `postgres_mcp_connect` con ese `profileId` → `connectionId` = `postgres-mcp/<profileId>/restaurante`.
   - `postgres_mcp_query` solo con `SELECT`, `SHOW` o `EXPLAIN`. Incluir `validationQueries` (lista vacía si no hay literales).
2. **`scripts/db/estado.sh`**: conexión y migraciones frente al repositorio (para el usuario).
3. **`scripts/db/psql.sh -Atc "select ..."`**: consulta puntual; pide confirmación en `opencode.json`. Las credenciales se leen de `.env`; nunca pegarlas.

## Reglas
- Solo lectura. Escrituras, `bulk_load_csv`, `add_connection` y `remove_connection` requieren orden explícita del usuario (en `opencode.json` están en `ask` o `deny`).
- No usar el perfil `posgrado-db-local-v2`: es otra base ajena al restaurante.
- No imprimir contraseñas, JWT ni hashes de contraseña en la respuesta.
- Antes de citar una tabla, verificar que existe (`information_schema.tables`).
- Columnas: `snake_case` con prefijo `id_` (regla de `AGENTS.md`).

## Ejemplo de consulta segura
```sql
SELECT version, description, success, installed_on
FROM flyway_schema_history
ORDER BY installed_rank;
```
