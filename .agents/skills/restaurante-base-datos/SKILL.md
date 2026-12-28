---
name: restaurante-base-datos
description: "Consultar la base PostgreSQL del restaurante en solo lectura (MCP restaurante-db, scripts/db/estado.sh, scripts/db/psql.sh). Usar para inspeccionar tablas, verificar migraciones aplicadas, revisar datos de caja, ventas o inventario y contrastar lo que dice el código con lo que hay en la base."
---

# Consultas a la base del restaurante

Consulta `scripts/db/psql.sh` y la sección aplicable de `docs/plan-implementacion-por-etapas.md`. Sigue `AGENTS.md` §§4–6. Para editar espera aprobación del plan. El usuario compila, ejecuta typecheck y build e inicia los servidores.

## Cuándo usar
- Verificar el estado de migraciones (`flyway_schema_history`).
- Comprobar datos de una sesión de caja, venta, inventario o usuario.
- Contrastar una afirmación del código con datos reales.

## Vías, de preferencia
1. **MCP `restaurante-db`** (definido en `.mcp.json` y `opencode.json`, lanzado por `scripts/db/mcp-postgres.sh`). Flujo:
   - `postgres_mcp_list_connection_profiles` → usar el perfil `restaurante-db (env)`.
   - `postgres_mcp_connect` con ese `profileId` → `connectionId` = `postgres-mcp/<profileId>/restaurante`.
   - `postgres_mcp_query` solo con `SELECT`, `SHOW` o `EXPLAIN`. Incluir `validationQueries` (lista vacía si no hay literales).
2. **`scripts/db/estado.sh`**: conexión y migraciones frente al repositorio (solo lectura, permitido sin confirmación).
3. **`scripts/db/psql.sh -Atc "select ..."`**: consulta puntual; pide confirmación en `opencode.json`. Las credenciales se leen de `.env`; nunca pegarlas.

## Reglas
- Solo lectura. Escrituras, `bulk_load_csv`, `add_connection` y `remove_connection` requieren orden explícita del usuario (en `opencode.json` están en `ask` o `deny`).
- No usar el perfil `posgrado-db-local-v2`: es otra base ajena al restaurante.
- No imprimir contraseñas, JWT ni hashes de contraseña en la respuesta.
- Antes de citar una tabla, verificar que existe (`information_schema.tables`). Tablas actuales: `sesiones_caja`, `movimientos_caja`, `gastos`, `custodias_efectivo`, `retiros_propietario`, `ventas`, `pagos_venta`, `devoluciones`, `lotes_inventario`, `movimientos_inventario`, `usuarios`, `flyway_schema_history`, entre otras.
- Columnas: `snake_case` con prefijo `id_` (regla de `AGENTS.md`).

## Ejemplo de consulta segura
```sql
SELECT version, description, success, installed_on
FROM flyway_schema_history
ORDER BY installed_rank;
```


## Relacionadas
- `restaurante-verificacion` para ejecutar pruebas.
- `restaurante-migraciones-flyway` para cambios de esquema.

## Control de salida

Verifica current_database() y usa el connectionId devuelto. Distingue conexión fallida de cero resultados. Distingue evidencia observada y verificaciones pendientes.
