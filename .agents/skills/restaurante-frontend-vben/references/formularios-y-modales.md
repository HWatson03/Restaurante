# Formularios y modales

## Patrón de modales y diálogos

Aplica este patrón al crear, modificar o revisar un modal o diálogo. Corrige los desvíos que encuentres en los diálogos incluidos en la tarea. Reutiliza el componente de Ant Design Vue o Vben que ya emplea el flujo y sus opciones para personalizar la presentación.

- **Encabezado.** Distingue el encabezado del cuerpo con un fondo de superficie levemente diferenciado y un borde inferior visible. Usa los colores del tema y verifica el resultado en modo claro y oscuro. Titula el diálogo según la acción, por ejemplo «Editar producto», e identifica el registro cuando sea útil.
- **Cierre.** Coloca la **X** en la esquina superior derecha con fondo rojo o con el icono de color rojo para facilitar su identificación. Asegura contraste suficiente e icono legible en los temas claro y oscuro, nombre accesible «Cerrar» y foco visible. Conserva las interacciones nativas del componente. Escape y la X deben seguir la misma lógica de cierre, salvo cuando el flujo requiera una restricción explícita.
- **Acciones.** Separa el pie del cuerpo y reserva sus botones para las acciones del diálogo. Si «Cancelar» solo cierra el diálogo igual que la X, retíralo. Si ejecuta una acción distinta, como detener un proceso, consérvala con una etiqueta que indique la consecuencia. Distingue la acción principal y muestra su estado de envío. En una confirmación destructiva, identifica el registro y explica la consecuencia.

## Formularios y verificación

- Agrupa los campos por tarea con etiquetas visibles y sus unidades. Usa una columna en móvil cuando el espacio lo requiera. Conserva las reglas de visibilidad y el envío nativo cuando aplique.
- Cuando se repitan artículos o registros, usa grupos con cabecera, nombre del registro si está disponible, borde y separación. Coloca en la cabecera la acción que quita ese grupo y nómbrala con su objeto, por ejemplo «Quitar artículo». Usa el nombre o la posición para distinguirlo en su etiqueta accesible.
- Aplica la jerarquía de acciones y el patrón de [paneles desplegables](diseno-ui-ux.md#paneles-desplegables) también dentro de diálogos. Mantén el botón de registrar en el pie y las acciones de agregar, quitar o reportar junto a los campos que afectan.
- Al abrir, enfoca el primer campo útil. Comprueba que Enter respete selectores, fechas y texto multilínea. Al cerrar, devuelve el foco al disparador. Evita el cierre por clic fuera cuando pueda descartar cambios. Si hay datos sin guardar, usa la misma confirmación de descarte desde la X y Escape.
- Durante el envío, bloquea el cierre y los envíos repetidos, incluido Enter. Libera el indicador en todas las salidas. Si falla la validación, conserva los valores, vincula los errores al campo y enfoca el primero inválido. Revisa `#/api/request` antes de duplicar avisos.
- En un alta desde un selector, conserva el formulario padre y selecciona la opción creada al volver. Ofrece «Guardar y nuevo» cuando el flujo permita reiniciar los datos con seguridad.

Verifica el contraste y el foco, el cierre sin cambios, el descarte con cambios, la validación fallida y la recuperación después de un guardado confirmado con recarga fallida. En este último caso, conserva la confirmación y permite repetir solo la consulta.
