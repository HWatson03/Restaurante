# Diseño y accesibilidad en Yaps

- Revisa el encabezado del layout para evitar duplicar el título. Añade subtítulo si aclara alcance, sucursal o período. Reutiliza componentes Ant Design Vue y colores del tema Vben. Mantén el icono del módulo entre menú, inicio y pantalla.
- Destaca la acción principal con verbo y objeto. Usa variantes neutras para acciones secundarias y de peligro para las destructivas. Expresa estados con texto además del color.
- En `inicio/index.vue`, agrupa accesos por tarea y muestra solo destinos autorizados. En `reportes/index.vue`, acompaña indicadores con período y unidad cuando corresponda. Evita cifras ficticias durante la carga.

## Comprobación visual

Con la aplicación disponible, recorre el flujo en escritorio y móvil, en tema claro y oscuro si están habilitados. Prueba nombres largos, importes amplios y zoom. Comprueba que las acciones sigan accesibles sin desplazar horizontalmente toda la página.

Navega con Tab y Mayús+Tab. Comprueba orden lógico, foco visible, etiquetas de campos, nombres accesibles de botones con solo icono y contraste en selección, errores y estados deshabilitados. La información esencial debe estar disponible sin pasar el puntero.

Revisa carga, contenido, vacío, error, éxito y acceso restringido. Al cambiar de sucursal, retira los datos anteriores y descarta respuestas tardías.
