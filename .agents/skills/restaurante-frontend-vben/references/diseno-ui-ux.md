# Diseño y accesibilidad en Yaps

- Revisa el encabezado del layout para evitar duplicar el título. Añade subtítulo si aclara alcance, sucursal o período. Reutiliza componentes Ant Design Vue y colores del tema Vben. Mantén el icono del módulo entre menú, inicio y pantalla.
- Destaca la acción principal con verbo y objeto. Usa los significados y la jerarquía de acciones definidos abajo.
- En `inicio/index.vue`, agrupa accesos por tarea y muestra solo destinos autorizados. En `reportes/index.vue`, acompaña indicadores con período y unidad cuando corresponda. Evita cifras ficticias durante la carga.

## Alertas y jerarquía visual

- Reserva el botón primario sólido para la acción principal del formulario. Da a las acciones de apoyo un borde visible o un fondo suave. Usa los tokens semánticos del tema para distinguir propósito: primario para agregar o avanzar, advertencia para reportar o revisar una excepción y peligro para quitar o descartar.
- Acompaña el color semántico con una etiqueta concreta y, si acelera el reconocimiento, un icono familiar. Usa el slot de icono del botón de la biblioteca y comprueba que icono y texto queden centrados en la misma línea. Conserva la apariencia de botón para acciones que modifican el formulario.
- En acciones de advertencia, usa un fondo cálido suave y refuerza el contraste de texto, icono y contorno con los tokens del tema. Comprueba el botón sobre la superficie donde aparece, también al desplegarse y al recibir foco. Como mínimo, usa contraste de 4,5:1 para texto normal y de 3:1 para los indicadores visuales necesarios para reconocer el control o su estado.
- En flujos rápidos, da prioridad visual a los campos y a la acción principal. Usa `Alert` para un bloqueo, un riesgo o un estado que cambie el siguiente paso. Indica qué pasa y qué puede hacer la persona.
- Coloca las instrucciones de un campo junto a ese campo, en texto breve. Muestra el detalle al activar la opción que lo necesita. Usa un ejemplo corto si aclara cómo llenar un valor.
- Muestra los errores de validación junto al campo que se puede corregir. Reserva los avisos generales para problemas que afectan al formulario o a la pantalla completa, como una carga fallida. Evita repetir un mismo mensaje en varios lugares.

## Notificaciones operativas

- Para confirmar un guardado o comunicar un resultado que permite seguir trabajando, usa `Notification` de Ant Design Vue, con el contexto del tema de la aplicación. Presenta una tarjeta en la esquina superior derecha, debajo de la barra, con título breve, icono y borde lateral semánticos. Añade descripción solo si aporta una consecuencia o un siguiente paso.
- Muestra el éxito cuando el servidor confirme la operación. Si se inició desde un diálogo, espera a que este cierre. Mantén el foco en el flujo. Sustituye los avisos pequeños de `message` y las confirmaciones centradas de SweetAlert en las operaciones del alcance que se creen o mejoren.
- Para confirmaciones breves, usa un botón **Cerrar** y una barra inferior de 5 segundos. Pausa el cierre automático mientras el cursor o el foco estén en la tarjeta. Con movimiento reducido, conserva el tiempo de lectura con una barra estática. Los avisos que requieren una acción o una corrección deben seguir disponibles hasta que la persona pueda atenderlos.
- Usa una clave estable para agrupar avisos repetidos de la misma operación o incidente. Mantén los errores de campo junto al control, los bloqueos junto a la acción afectada y las decisiones que requieren confirmación en el diálogo correspondiente.
- Reutiliza la confirmación de `inventario/Recepciones.vue` como referencia. Comprueba apertura, cierre manual, expiración, pausa y avisos repetidos en claro y oscuro. En móvil, asegúrate de poder leer y cerrar la tarjeta sin tapar el control que la persona necesita para continuar.

## Paneles desplegables

- Coloca el contenido desplegado junto al botón que lo abre y dentro del mismo grupo. Dale fondo suave, borde o franja lateral del mismo tono semántico que el botón y espacio interior para distinguir dónde empieza y termina. Mantén juntos sus instrucciones, campos y errores. Deja los campos habituales a la vista y muestra los de excepción al activar la opción.
- Vincula el botón al panel con `aria-expanded` y `aria-controls`. Si el panel tiene un rol de grupo, dale un nombre con `aria-labelledby`. Comprueba la relación al desplegar y plegar, también cuando hay varias instancias en la pantalla.
- Usa `inventario/Recepciones.vue` como referencia local. **Reportar piezas no aptas** abre un panel de advertencia con la cantidad, el motivo y un resumen del stock resultante. **Agregar otro artículo** usa un fondo primario suave. **Registrar recepción** conserva el botón primario sólido.

## Comprobación visual

Con la aplicación disponible, recorre el flujo en escritorio y móvil, en tema claro y oscuro si están habilitados. Prueba nombres largos, importes amplios y zoom. Comprueba que las acciones sigan accesibles sin desplazar horizontalmente toda la página.

En formularios repetibles, prueba con dos o más grupos. Comprueba que se distingan sus límites, que cada acción se entienda dentro del grupo al que pertenece y que el contenido desplegado quede asociado a su botón. Revisa la jerarquía con los estados inicial, desplegado, inválido y ocupado.

Navega con Tab y Mayús+Tab. Comprueba orden lógico, foco visible, etiquetas de campos, nombres accesibles de botones con solo icono y contraste en selección, errores y estados deshabilitados. La información esencial debe estar disponible sin pasar el puntero.

Revisa carga, contenido, vacío, error, éxito y acceso restringido. Al cambiar de sucursal, retira los datos anteriores y descarta respuestas tardías.
