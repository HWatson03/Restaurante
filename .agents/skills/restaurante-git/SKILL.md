---
name: restaurante-git
description: "Preparar mensajes de commit, crear commits, revisar qué falta por subir o publicar cambios de Restaurante Yaps con Git. Usar ante «sube los cambios», «haz commit», «push al remoto» o «verifica si se subió». Para revisar defectos del código usar restaurante-code-review."
---

# Git de Restaurante

Aplica AGENTS.md §§2, 4–6 y 8. Respeta el alcance del mensaje actual. La selección de esta skill no autoriza escrituras.

- Si piden un mensaje, entrega el texto sin modificar Git. Para una consulta de estado basta con leer.
- Si piden solo commit, termina tras el commit. Si piden subir commits existentes, conserva el índice y el árbol tal como están.
- «Sube todos los cambios» incluye preparar y confirmar los cambios necesarios y publicar los commits pendientes. Si el alcance es parcial, respétalo también al revisar los commits que saldrán.
- No edites código para resolver hallazgos durante una publicación sin el plan aprobado. No compiles ni arranques servidores.

## Revisar antes de escribir

Desde la raíz, consulta `git status --short --branch`, `git branch -vv`, `git diff --stat`, `git diff --cached --stat` y `git log -3 --oneline`. Inspecciona los archivos nuevos y ambos diffs. Distingue lo ya preparado de lo que se pidió incluir.

Para publicar, identifica la rama con `git branch --show-current` y comprueba todas las URL de envío con `git remote get-url --push --all origin`. Oculta credenciales. El destino habitual es `https://github.com/HWatson03/Restaurante.git` o su equivalente SSH. Comprueba que corresponde al destino solicitado. Si hay varios destinos, HEAD separado o una rama de seguimiento distinta de la esperada, aclara cualquier ambigüedad antes de enviar. Crear una rama remota requiere orden explícita.

Actualiza la referencia con `git fetch origin` cuando corresponda y compara con la rama de destino. Para el caso habitual usa `git rev-list --left-right --count '@{u}...HEAD'` y `git log --oneline '@{u}..HEAD'`. El primer número indica commits exclusivos del remoto. Si los hay, detén la publicación e informa de la divergencia. No fusiones, reescribas ni fuerces el historial.

Revisa cada commit saliente, incluidos los cambios intermedios, y el contenido que se va a confirmar. Detecta secretos, archivos .env reales, credenciales, respaldos, registros y artefactos generados. No imprimas valores sensibles. Si detectas un secreto, detén el envío e indica el archivo y el riesgo. Revisa .env.example como plantilla.

## Confirmar los cambios solicitados

Prepara rutas explícitas con `git add -- <rutas>`. Usa `git add -A` solo si se pidió todo y ya revisaste el alcance. Conserva el trabajo ajeno. Si hay cambios preparados fuera del alcance, evita incluirlos o deshacerlos. Para archivos completos y separados puedes usar `git commit --only -F <mensaje> -- <rutas>` tras revisar el contenido completo de esas rutas. Si se solapan cambios parciales y no puedes separarlos con seguridad, pide precisión.

Deja `git diff --cached --check` al usuario y revisa el diff que entrará al commit. Usa Conventional Commits en español, con un resumen breve y viñetas cuando aclaren el alcance. No añadas atribuciones de agentes. Ejemplo de mensaje

```text
feat: registra la recepción de insumos

- Vincula los lotes con la recepción de origen.
- Muestra el detalle de la recepción en inventario.
```

Confirma con `git commit -m "<resumen>"` o con un archivo de mensaje temporal. Si no hay cambios que confirmar, revisa si hay commits pendientes. Evita commits vacíos.

## Publicar y comprobar

Vuelve a verificar qué commits saldrán. Con la rama y el destino confirmados, usa `git push origin "HEAD:refs/heads/$rama"`, donde `rama` es el nombre validado. No uses push forzado, etiquetas ni publicación de todas las ramas. Si falla una revisión de autorización, explica el motivo y el destino exacto. No intentes eludirla.

Compara `git rev-parse HEAD` con el hash devuelto por `git ls-remote --exit-code --heads origin "refs/heads/$rama"` para el mismo destino. Si las URL de lectura y escritura difieren, verifica el destino de escritura. Ejecuta `git status --short --branch`. Informa del hash, rama, remoto, cambios pendientes y comprobaciones realizadas. Distingue un commit local, un envío aceptado y una sincronización verificada.
