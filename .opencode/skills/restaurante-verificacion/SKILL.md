---
name: restaurante-verificacion
description: Elegir y ejecutar las verificaciones adecuadas (compilación, pruebas, typecheck, lint, OpenAPI) según los archivos cambiados en el restaurante, y reportar resultados reales. Usar antes de dar por terminado cualquier cambio o cuando el usuario pida comprobar que algo funciona.
---

# Verificación del restaurante

Ninguna tarea está terminada sin verificación. Lo que no se pudo verificar se dice explícitamente, nunca se presenta como “funciona”.

**Regla del usuario (vale para todos los agentes, ver `AGENTS.md` §6):** el usuario ejecuta a mano el typecheck, la compilación, el build y el arranque de backend y frontend. El agente **no** ejecuta `typecheck`, `vue-tsc`, `compile`, `build:antd`, `dev:antd`, `spring-boot:run` ni `scripts/verificar.sh`, y no deja servidores en segundo plano. Lo que el agente sí verifica: pruebas unitarias acotadas (`vitest run <archivo>`), `eslint` sobre los archivos tocados y lectura del código. Los comandos que no ejecutó van en el bloque "Para que lo ejecutes tú" del reporte.

## 1. Elige los comandos según lo que cambiaste

Las filas de compilación, typecheck y build de esta tabla son para que el usuario las ejecute; el agente las anota en el reporte sin correrlas.

| Cambiaste | Ejecuta | Estado en la última revisión (2026-12-07) |
| --- | --- | --- |
| Cualquier `backend/src/main/java` | `./backend/mvnw -o -q -f backend/pom.xml -DskipTests compile` | OK, Java 21.0.13 |
| Lógica de dominio con pruebas unitarias | `./backend/mvnw -f backend/pom.xml -Dtest=NombreTest test` | No ejecutado (ver §3) |
| Flujo de base, concurrencia, idempotencia | `./backend/mvnw -f backend/pom.xml -Dtest=NombreIntegrationTest test` | No ejecutado: usa la base del `.env` (ver §3) |
| Migraciones o entidades JPA | Compilación + prueba de integración del dominio afectado | No ejecutado |
| `frontend/apps/web-antd/src` (pruebas) | `cd frontend && pnpm exec vitest run --dom apps/web-antd/src` | 3 archivos, 15 pruebas OK |
| `frontend/apps/web-antd` (tipos) | `cd frontend && pnpm --filter @vben/web-antd typecheck` | 0 errores |
| Archivos de frontend (estilo) | `cd frontend && pnpm lint` | No ejecutado en esta revisión |
| Cambio de API pública | Revisar `backend/openapi/openapi.yaml` contra el controlador | Manual |
| Build completo del frontend | `cd frontend && pnpm build:antd` | No ejecutado |

Ejecuta primero compilación y pruebas unitarias; deja las de integración para el final.

## 2. Cómo ejecutar

- Ejecuta el comando exacto, con el directorio correcto. Los comandos de backend se lanzan desde la raíz del repositorio; los de frontend, desde `frontend/`.
- Si el resultado es largo, muestra el resumen (`Tests run:`, `BUILD SUCCESS|FAILURE`, `Test Files`, `Tests`) y la primera línea de cada error.
- Si un comando falla, no cambies la prueba para que pase. Determina si el fallo es tuyo o preexistente (repite en el estado anterior con `git stash` **solo si el usuario lo autoriza**; si no, compara con la rama y explica).

## 3. Pruebas de backend con base de datos

- Requieren PostgreSQL con la configuración de `.env` (`DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `JWT_SECRET`). Hay un PostgreSQL escuchando en `localhost:5432` en esta máquina.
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

Pendiente de verificar
- [qué y por qué]
```

Si todo pasó, dilo con el número de pruebas. Si algo no se ejecutó, dilo en la primera frase del reporte.
