# Formularios y modales

Consulta la edición de productos y variantes en `catalogo/productos/index.vue`. Reutiliza el diálogo local cuando encaje.

- Centra el modal y titúlalo con verbo y objeto, como «Editar producto». Identifica el registro. Agrupa campos por tarea con etiquetas visibles, unidades y una columna en móvil. Conserva las reglas de visibilidad y el envío nativo cuando aplique.
- Separa el pie del contenido. Ofrece Cancelar y una acción principal con indicador de envío. En una acción destructiva identifica el registro y explica la consecuencia antes de confirmar.
- Al abrir enfoca el primer campo útil. Comprueba que Enter respete selectores, fechas y texto multilínea. Al cerrar devuelve el foco al disparador. Evita que un clic fuera descarte una edición. Con cambios pendientes confirma el descarte al cancelar, pulsar Escape o usar la X.
- Durante el envío bloquea el cierre y los envíos repetidos, incluido Enter. Libera el indicador en todas las salidas. Si falla la validación, conserva los valores, vincula errores al campo y enfoca el primero inválido. Revisa `#/api/request` antes de duplicar avisos.
- En altas desde selectores preserva el formulario padre y selecciona la opción creada al volver. Ofrece «Guardar y nuevo» solo cuando el flujo permita reiniciar los datos con seguridad.

Prueba cancelar sin cambios, descartar con cambios, corregir un error y guardar con recarga fallida. Si el guardado se confirmó, conserva la confirmación y permite repetir solo la consulta.
