# Agentes de Yaps

Abre la raíz de Restaurante como proyecto de confianza y revisa los comandos MCP antes de habilitarlos. Las skills viven en `.agents/skills/`. Edita ahí cada procedimiento una sola vez. Conserva los enlaces simbólicos al clonar en otro equipo.

| Cliente | Instrucciones y skills | Configuración MCP |
| --- | --- | --- |
| [Codex](https://developers.openai.com/codex/skills/) | AGENTS.md y .agents/skills | .codex/config.toml en proyecto de confianza |
| [Claude Code](https://code.claude.com/docs/en/skills) | CLAUDE.md importa AGENTS.md y .claude/skills apunta a la fuente | .mcp.json |
| [OpenCode](https://opencode.ai/docs/skills) | AGENTS.md y .opencode/skills enlazado a la fuente compartida | opencode.json |
| [Antigravity y agy](https://antigravity.google/docs/customization-discovery/) | AGENTS.md y .agents/skills | .agents/plugins/yaps/mcp_config.json dentro del plugin local yaps |

Reabre el proyecto o inicia una sesión nueva tras cambiar la configuración. Si se pide confianza o habilitación del plugin, revisa las rutas y acepta solo en tu proyecto local. La validación del plugin AGY cuenta solo las skills empaquetadas con él. Las siete skills de Yaps se descubren por separado en el proyecto.

Si un cliente solo lee archivos, indícale «Lee AGENTS.md y .agents/skills/restaurante-diagnostico-incidentes/SKILL.md antes de revisar la caja». Si no puede leer el repositorio ni admite MCP, estas configuraciones no lo conectan.

Para publicar, pide por ejemplo «Usa `restaurante-git` para incluir todos los cambios y subirlos a la rama actual de `origin` en `HWatson03/Restaurante`». Para revisar sin publicar, pide «Indica qué commits faltan por subir y propón un mensaje sin modificar Git».

## Elegir la guía

Todas llevan el prefijo `restaurante-`. Usa el nombre completo al invocarlas. Por ejemplo, en Codex pide «Usa $restaurante-diagnostico-incidentes para revisar un reintento de QR sin escribir datos». En Claude Code prueba `/restaurante-diagnostico-incidentes`.

| Necesidad | Sufijo |
| --- | --- |
| Coordinar varias capas o revisar un diff | feature-integral |
| Servicios Spring Boot, permisos y transacciones | backend-modulo |
| Pantallas y componentes Vue | frontend-vben |
| Contrastar cliente, controlador y OpenAPI | integracion-api |
| Consultar PostgreSQL o preparar migraciones Flyway | base-datos |
| Investigar fallos o conciliar saldos en lectura | diagnostico-incidentes |
| Preparar commits o publicar con autorización | git |

Cada carpeta contiene SKILL.md, metadatos en agents/openai.yaml y ejemplos en evals/. En una sesión limpia prueba las consultas de trigger-queries.json sin mencionar la skill y compara su selección con should_trigger. En otra sesión evalúa la respuesta al prompt de evals.json frente a expected_output y los archivos indicados. La validez del formato no mide la selección automática.

## Servidores locales

- PostgreSQL reutiliza scripts/db/mcp-postgres.sh y la configuración local de base de datos. Comprueba el perfil restaurante-db (env) y la base restaurante. Usa solo lectura conforme a AGENTS.md. Este servidor general es independiente de los límites del MCP operativo.
- Operaciones usa scripts/mcp/operaciones.sh, Python 3 y psql. En Codex y OpenCode se llama restaurante_operaciones, en Claude restaurante-operaciones y en el plugin yaps de AGY se identifica como ops. El otro servidor del plugin es db.
- Codebase Memory queda deshabilitado en Codex y OpenCode hasta disponer del ejecutable codebase-memory-mcp en PATH y autorizar su uso. Para habilitarlo cambia enabled a true en el cliente elegido. En Claude Code y AGY, una vez disponible, agrega dentro de mcpServers la entrada `"codebase-memory-mcp": {"command": "codebase-memory-mcp", "args": []}`. Verifica el alcance de indexación antes de usarlo con archivos privados.

### Alcance de Operaciones

Configura en el .env local MCP_ID_USUARIO y MCP_ID_SUCURSAL con los identificadores positivos de tu usuario autorizado y su sucursal. Reinicia el cliente al cambiarlos. No expongas este proceso por red. Es un asistente local de diagnóstico con identidad configurada por el operador. No autentica una sesión JWT ni sustituye los controles del servidor de la aplicación. Quien controle el archivo local puede cambiar la identidad. Mantén las credenciales de PostgreSQL con los mínimos privilegios necesarios.

Las herramientas no aceptan argumentos. La consulta de Flyway es técnica y no requiere los dos identificadores. Las otras siete verifican la asignación activa y el permiso en la misma sentencia de lectura. Se excluyen registros archivados de los diagnósticos operativos. Una consulta denegada devuelve error. Un resultado vacío es distinto de un fallo de conexión.

| Herramienta | Permiso | Alcance |
| --- | --- | --- |
| consultar_estado_cajas | reportes.consultar | Conteo por estado |
| detectar_diferencias_caja | reportes.consultar | Cierres con diferencia distinta de cero |
| verificar_integridad_ventas | ventas.consultar | Pedido, caja y total compatibles |
| detectar_inconsistencias_pagos | ventas.consultar | Suma por venta y pagos ausentes |
| consultar_movimientos_inventario | inventario.consultar | Conteo por tipo de movimiento |
| verificar_permisos_usuario | roles.administrar | Códigos efectivos del propio actor configurado |
| consultar_migraciones_aplicadas | Sin ámbito operativo | Versión y éxito de Flyway |
| auditar_devoluciones | ventas.consultar | Venta de la misma sesión y suma de líneas |

Para mantener estos controles compara scripts/mcp/operaciones.py con AccesoRepository.permisosEfectivos y Permiso.java cuando cambie la política de acceso. Los conteos ayudan a localizar inconsistencias. No certifican todos los saldos ni corrigen registros.

## Comprobaciones locales desde la raíz

```bash
python3 -B scripts/mcp/test_operaciones.py
bash -n scripts/mcp/operaciones.sh
agy plugin validate .agents/plugins/yaps --strict
codex mcp get restaurante_operaciones
```

Las pruebas usan una conexión simulada. Para comprobar el cliente pide listar herramientas y consultar migraciones. Después de configurar el ámbito, contrasta una operación permitida y una denegada con la asignación conocida. No envíes capturas de credenciales ni datos de pago.
