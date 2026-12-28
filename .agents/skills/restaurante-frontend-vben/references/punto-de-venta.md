# Punto de venta y caja

## Carta, pedido y cobro

Revisa `ventas/index.vue` y `#/api/restaurante/ventas`. Conserva la separación entre Carta, Pedido y el diálogo «Cobrar pedido».

- En escritorio facilita consultar carta y pedido juntos. En pantallas estrechas mantén a mano el resumen y el acceso al pedido sin tapar la última línea. Separa los controles táctiles para evitar pulsaciones accidentales. Permite revisar producto, variante y cantidad antes de cobrar.
- Muestra importes en BOB con el formateador compartido. Distingue estimaciones de importes confirmados por el servidor. Conserva medios de pago y reglas del contrato.
- Comprueba el permiso efectivo de cobro. Al confirmar muestra progreso y bloquea nuevos envíos por clic, toque o teclado. Revisa dónde se genera y conserva la clave de idempotencia.
- Si se pierde la respuesta, evita indicar éxito o fracaso definitivo. Conserva los datos del intento y reutiliza su clave únicamente con la misma operación y contenido. Si se confirmó el cobro y falla la recarga, muestra la confirmación y ofrece actualizar la consulta sin volver a cobrar.

## Caja

En `caja/index.vue`, prioriza el estado de la sesión y las acciones autorizadas. Distingue efectivo esperado, declarado y diferencia cuando el contrato y los permisos permitan mostrarlos. Respeta el momento en que cada importe puede revelarse. Expresa el signo y el significado de la diferencia con texto.

Comprueba doble toque, respuesta perdida, cambio de sucursal durante la consulta y usuario sin permiso de cobro mediante simulaciones o pruebas acotadas. Evita generar operaciones reales para una comprobación visual.
