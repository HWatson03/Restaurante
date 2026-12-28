---
name: restaurante-verificacion
description: "Seleccionar verificaciones permitidas según los cambios y separar resultados reales de comprobaciones manuales del usuario."
---

# Verificación del restaurante

Consulta `AGENTS.md` y la sección aplicable de `docs/plan-implementacion-por-etapas.md`. Sigue `AGENTS.md` §§4–6. Para editar espera aprobación del plan. El usuario compila, ejecuta typecheck y build e inicia los servidores.

Ninguna tarea está terminada sin verificación. Lo que no se pudo verificar se dice explícitamente, nunca se presenta como “funciona”.

**Regla del usuario (vale para todos los agentes, ver `AGENTS.md` §6):** el usuario ejecuta a mano el typecheck, la compilación, el build y el arranque de backend y frontend. El agente **no** ejecuta `typecheck`, `vue-tsc`, `compile`, `build:antd`, `dev:antd`, `spring-boot:run` ni `scripts/verificar.sh`, y no deja servidores en segundo plano. Lo que el agente sí verifica: pruebas unitarias acotadas (`vitest run <archivo>`), `eslint` sobre los archivos tocados y lectura del código. Los comandos que no ejecutó van en el bloque "Para que lo ejecutes tú" del reporte.

## 1. Selección de pruebas
Desde frontend usa pnpm exec eslint sobre archivos tocados y pnpm exec vitest run --dom sobre el archivo de prueba correspondiente. Para backend revisa estáticamente transacciones y tests. Contrasta contratos con OpenAPI. Consulta AGENTS.md §6 para copiar al informe los comandos manuales aplicables.

## 2. Fallos
Registra el comando, directorio, resultado y primer error sin secretos. Si la causa es incierta informa y conserva las pruebas y el árbol de trabajo.

## 3. Pruebas de backend con base de datos

- Requieren PostgreSQL con la configuración de `.env` (`DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `JWT_SECRET`).
- Las pruebas de integración escriben datos en esa base. **Antes de ejecutarlas, pregunta al usuario** si puedes usar la base del `.env` o si quiere una base de pruebas separada.
- No copies ni muestres el contenido de `.env` ni `JWT_SECRET` en el reporte.

## 4. Qué pruebas faltan revisar

Para un cambio de backend, verifica que existan casos para:

- Caso exitoso.
- Permiso denegado (`403`).
- Sucursal ajena (`404`).
- Entrada inválida (`400`).
- Reintento con la misma `Idempotency-Key` (si escribe): mismo resultado, sin efectos duplicados.
- Concurrencia (si compite por un recurso): al menos una prueba que lo ejercite o una nota de que no existe.

## 5. Reporte final

Formato obligatorio:

```
Verificación
- [comando] → OK / FALLA (resumen)
- [comando] → no ejecutado: [motivo]

Para que lo ejecutes tú
- [qué y por qué]
```

Si todo pasó, dilo con el número de pruebas. Si algo no se ejecutó, dilo en la primera frase del reporte.

## Control de salida

Separa lectura estática, ejecución real y comandos reservados al usuario. Distingue evidencia observada y verificaciones pendientes.
