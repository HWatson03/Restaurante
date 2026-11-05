# Dudas y especificaciones pendientes — Yaps

> Respuestas conservadas como antecedentes. Las decisiones posteriores y el orden de ejecución están consolidados en el [plan de implementación por etapas](plan-implementacion-por-etapas.md). La pregunta 12 sigue pendiente por falta de información.

Documento de trabajo para completar [el alcance original](alcance-proyecto-restaurante.md). Las preguntas provienen de la auditoría funcional y técnica. Las propuestas indicadas aquí todavía no son decisiones aprobadas.

Responde debajo de cada pregunta. Puedes escribir «acepto la propuesta» donde exista una o «propón tú» cuando prefieras delegar la decisión. No es necesario conocer términos técnicos.

## 1. Decisiones confirmadas que se conservan

- Se permite cerrar caja con diferencia, con motivo obligatorio. El administrador verá la diferencia y el nombre de quien cerró.
- Las devoluciones completas y parciales se pagan exclusivamente en efectivo, aunque la venta se haya cobrado por QR. Las parciales quedan a criterio de la cajera según el producto.
- Las devoluciones no reponen insumos al inventario y requieren descripción del motivo.
- Una modificación temporal de receta afecta solo la venta específica; no modifica la receta original ni las siguientes ventas.
- QR se utiliza para ingresos. Los gastos y egresos de la sucursal se pagan en efectivo.
- No hay anulación de ventas en el alcance actual.
- La disponibilidad objetivo y los tiempos de recuperación quedan para más adelante.
- Se mantiene historial de movimientos y auditoría de creación/modificación, sin exigir historial de precios ni de cada cambio de campo.

## 2. Pedido, preparación, cobro y entrega — bloquea el diseño

**01. ¿En qué orden se trabaja normalmente: registrar pedido → cobrar → preparar → entregar, o se prepara antes de cobrar?** Describe también si existen excepciones.

**Respuesta:** El orden es registrar pedido → cobrar → preparar → entregar solo hay excepciones cuando los dueños del lugar piden en ese caso ellos no pagan

**02. ¿El sistema debe mostrar pedidos pendientes, en preparación y entregados, o basta con registrar el pedido y su cobro?** Indica quién cambia cada estado si necesitas seguimiento.

**Respuesta:**  basta con registrar el pedido y su cobro

**03. ¿En qué momento debe descontarse el inventario: al cobrar o al iniciar la preparación?** Si se cocina antes de cobrar, hace falta registrar ese consumo aunque el pedido finalmente no se pague.

**Respuesta:** Al cobrar, no se pasa a cocina a menos que se haya hecho el cobro asi funciona actualmente el lugar

**04. ¿Un pedido pendiente aparta insumos para que otra cajera no los venda?** Si los aparta, ¿cuándo se liberan: al descartarlo, después de cierto tiempo o al cerrar la jornada?

**Respuesta:** Si te refieres a cuando la cajera esta registrnado el pedido como pedido pendiente, si se apartan los insumos para que otra cajera no los venda, al descartarlo tambien se libera lo que se aparto

**05. ¿Qué se hace con un pedido que el cliente abandona antes de pagar?** Distingue si todavía no se preparó o si ya se preparó. Descartar un pedido sin cobrar es distinto de anular una venta cobrada.

**Respuesta:** Segun lo que determine mas arriba no se prepara un pedido sin ser pagado en su totalida

**06. ¿Cómo confirma la cajera que recibió un pago QR?** ¿Solo confirmación manual, número de transacción, imagen de respaldo u otro dato?

**Respuesta:** Solo confirmación manual

**07. Si el cliente ya pagó por QR, pero al registrar la venta falta stock o falla la conexión, ¿cómo debe continuar la operación?** Hace falta poder identificar el cobro recibido y resolverlo sin duplicar la venta.

**Respuesta:** La cajera verificara el pago por QR y revisara el historico de transacciones registrado dentro del sistema, por lo que  si el pago fue efectuado y existe el registro dentro del sistema, no pasa nada, pero en caso de que no exista el pedido dentro del sistema, se registra el pedido

**08. Confirma la regla definitiva de precios: ¿se conserva el precio mostrado al crear el pedido o se actualiza antes de cobrar?** Hubo textos contradictorios durante la edición. La confirmación del precio actualizado con el cliente fue una propuesta del asistente, no una decisión expresamente aprobada. Si el total cambia, ¿debe la cajera aceptarlo antes de registrar el pago?

**Respuesta:** Se conservan los precios al momento de crear el pedido, en la sigueinte venta se actualizan los costos si es que se hizo algun ajuste

**09. ¿Qué modificaciones se permiten en un pedido antes de cobrar?** Por ejemplo: cantidades, productos, variantes y extras. ¿Una venta ya cobrada queda fija y solo admite devoluciones?

**Respuesta:** Una venta ya cobrada queda fija y solo admite devoluciones, las modificaciones adminitidas por un pedido  puede ser las cantidades, los extras los productos y las variantes, si no entiendes algo en esta pregunta dime

**10. En pagos mixtos, ¿los importes introducidos deben sumar exactamente el total?** Propuesta: exigir igualdad, ya que no se registran dinero entregado ni cambio. ¿Se permiten pagos incompletos pendientes o todos se completan en una sola operación?

**Respuesta:** todos los pagos se deben de completar en una sola operación, ya sea un porcentaje por QR y efectivo, pero todos los pagos deben de ser efectuados, y no se dejaran pagos pendientes, y si el fdracionamiento de QR y efectivo debe de sumar el total en este caso que haya la facilidad de mostrar el saldo a pagar, a que me voy si un cliente viene y hace su pedido e indica que va a fragmemtar el pago por 2 medios, la cajera que tenga la seleccio de pago sividido o fragmentado donde se introduzca el pago ya sea en efectivo o QR y que muestre el saldo a pagar asi no salimos del sistema para usar la calculadora o algo parecido, asi tambien la cajera tiene la facilidad de proporcionarle el saldo a pagar con el otro metodo de pago al cliente en el mismo instante jejejejejeje

## 3. Menú, variantes, extras y recetas — bloquea el diseño

**11. ¿El MVP tendrá únicamente precio de salón o también precios distintos para llevar y delivery?** La respuesta «se configurarán desde el salón» no aclara cuáles modalidades se implementan ahora.

**Respuesta:** Se implementaran los precios de salón y delivery, sin embargo el precio del delivery sera colocado como opcional, actualmente aun no hay delivery pero supongo que en un futuro si habra el precio para llevar es el mismo que el de salon

**12. ¿Qué opciones puede combinar el cliente en un mismo plato o combo?** Describe un ejemplo real completo: variante, guarnición obligatoria, extras y sustituciones permitidas. Indica cuáles opciones son incompatibles y si se pueden elegir varias.

**Respuesta:** a definir no tengo esta informacion

**13. ¿Los extras tienen precio adicional y las sustituciones pueden cambiar el precio?** ¿Quién administra esos importes y opciones?

**Respuesta:** los extras tienen precio adicional y las sustituciones que no esten entre las variates del platillo pueden cambiar el precio, el administrador de los importes y opciones es la cajera y el administrador del sistema

**14. Para porciones y extras «sin receta», ¿qué insumo y cantidad deben descontarse?** Propuesta: descuento directo para artículos como una botella; receta simplificada cuando una porción consume varios insumos, como papas y aceite. Incluye ejemplos reales.

**Respuesta:** Para las porciones y los extras sin receta se descontara el insumo y la cantidad que se indique en la receta, y para los extras sin receta se descontara el insumo y la cantidad unicamente, no es nnecesario una receta simplificada

**15. Cuando un combo incluye productos que también tienen receta propia, ¿utiliza esas recetas o tiene cantidades independientes?** Esto determina cómo evitar descontar dos veces los mismos ingredientes.

**Respuesta:** un combo tiene sus cantidades independientes y sus variantes independientes tambien

**16. ¿Una modificación temporal puede cambiar ingredientes y cantidades libremente o solo seleccionar alternativas configuradas?** ¿Exige motivo? Si una línea contiene dos platos, ¿puede modificarse solamente uno?

**Respuesta:** Una modificacion temporal no tiene la capacidad de cambiar ingredientes y cantidades libremente, solo puede seleccionar alternativas configuradas, en un pedido con 2 o 3 platillos debe de ser posible modificar solo uno o dos sin afectar el resto de la orden

**17. ¿Aceptas conservar en cada venta las cantidades realmente consumidas, incluyendo modificaciones temporales, además de la receta de referencia?** Esto permite explicar el consumo histórico sin alterar la receta habitual.

**Respuesta:**  Si esta bien conservar en cada venta las cantidades realmente consumidas, incluyendo modificaciones temporales, además de la receta de referencia

**18. Si la receta habitual cambia mientras hay pedidos pendientes, ¿estos conservan la anterior o usan la nueva?** ¿Se puede cambiar la receta de un pedido que ya empezó a prepararse?

**Respuesta:** No se puede preparar la receta de un pedido que ya empezó a prepararse, las modificaciones deben de hacerce antes de pagar por el consumo

**19. ¿La disponibilidad manual se controla por plato completo, por variante o por sucursal?** Si hay ingredientes suficientes pero la cajera lo deshabilita, se entiende que no debe venderse: confirma esa regla.

**Respuesta:** La cajera podrá marcar como agotado un plato o una variante específica en su sucursal. Si está marcado como agotado, el sistema impedirá venderlo aunque haya ingredientes disponibles

## 4. Unidades, rendimiento y preparación — bloquea el diseño

**20. ¿Cada insumo tendrá una unidad base fija para su saldo?** Ejemplo: pollo en unidades, carne en gramos y aceite en mililitros; las compras pueden llegar por cajas, kilos o litros. ¿Aceptas impedir cambiar esa unidad cuando ya hay movimientos, salvo una conversión controlada?

**Respuesta:** Sí. Cada insumo tendrá una unidad base fija para su inventario. Las compras podrán registrarse en otras presentaciones con una equivalencia definida. No se cambiará la unidad base después de registrar movimientos, salvo mediante una conversión que conserve el saldo y el historial.

**21. ¿El rendimiento de porciones es fijo por artículo o cambia por lote?** Ejemplo: un kilo de una compra rinde diez milanesas y otro rinde ocho. ¿Se registra el rendimiento esperado o el obtenido realmente?

**Respuesta:** se registra el obtenido realmente 

**22. ¿Se controlará la transformación de pollo entero en presas específicas?** Indica cuántas piezas salen y si importa distinguir pechuga, pierna, ala, etc., o si todas se manejan como «presa».

**Respuesta:** Si pero para ciertos platillos por ejemplo para el espiedo se puede hacer eso, pero para el broster ya le dejan las presas solamente no dejan el pollo entero.....

**23. ¿Se preparan productos por tandas que deban tener existencia propia?** Ejemplo: arroz cocido, postres o porciones preparadas. ¿Se descuenta materia prima al preparar la tanda o se estima el consumo al vender cada plato?

**Respuesta:** Por lo que se si se preparan por tandas pero no tienen una medida exacta....... 

**24. ¿Cómo se registran sobrantes aprovechables y mermas?** ¿Se pesa o cuenta lo real? ¿Se conservan productos preparados para el día siguiente y requieren vencimiento propio?

**Respuesta:** no se conservan productos para el dia siguiente, las mermas, sobrenates o aprovechables se registran en el sistema aun no tienen una balanza o algo asi para poder pesarlo. 

**25. ¿Quién define cuánto equivale una canasta, porción, paquete o caja?** ¿La equivalencia puede variar por artículo, presentación o lote? Si cambia, ¿debe aplicarse solo a operaciones nuevas?

**Respuesta:** las definiciones lo hace el administrador/dueño la equivalencia es indiferente por articulo o producto, se manejan por cajas, kilos, botellas y otras

**26. ¿Con qué precisión se registran cantidades?** Ejemplo: gramos enteros, kilos con tres decimales o fracciones de unidad. Puedes delegar la precisión técnica indicando qué cantidades se usan realmente.

**Respuesta:** Las unidades de ciertos articulos se registran como enteros, otros como decimales o fracciones...

## 5. Compras, lotes, inventario y conteos

**27. ¿Una compra pagada desde caja debe generar automáticamente el gasto y la salida de efectivo vinculados a la entrada de inventario?** Propuesta: una sola salida de dinero, sin duplicarla al registrar el gasto y el movimiento.

**Respuesta:** una compra desde caja no siempre va ligado a inventario, por ejemplo la dueña manda a que se compre esponjas..... eos no va a entrar al inventario por que no nos interesa ese articulo.... Solo se registra el gasto y la salida de efectivo

**28. ¿Cómo se registran compras pagadas directamente por el dueño con dinero que no pasó por caja?** ¿Existen compras a crédito, pagos posteriores o recepciones parciales? Indica si quedan fuera del MVP.

**Respuesta:** esto queda fuera del sistema

**29. ¿El costo se introduce por unidad, presentación comprada o total del lote?** ¿Incluye transporte u otros cargos? ¿El proveedor debe existir en un catálogo administrable?

**Respuesta:** El inventario por ahora solo gestiona insumos y productos con sus existencias, el precio de compra, trasnporte y demas se encarga el dueño

**30. Para la carga inicial, ¿se registrarán lotes, costos y vencimientos conocidos?** ¿Qué se hace si alguno de esos datos no está disponible?

**Respuesta:** Para la carga inicial no se usara los lotes solo sera usado la cantidad del insumo y la fecha de vencimiento, el manejo por Lote que quede opcional nada mas, trabajar por lotes no lo se.... manejamos papas por agranel.... y eso no tiene numero de lote..... solo se sabe que es papa nada mas

**31. ¿Qué debe ocurrir con lotes vencidos?** ¿Se bloquea su uso y se espera que la cajera registre la baja? Para lotes sin vencimiento, propuesta: consumir primero los recibidos antes. Confirma también si una venta puede consumir varios lotes.

**Respuesta:**  Si hay insumos con fecha de vencimiento proximo que aparezca una alerta, Si hay lotes con fecha de vencimiento cerca igual que aparezca una alerta, si hay producto vencido que se restrinja la venta de ese producto o insumo en especifico, una venta puede soncumir diferentes lotes, es decir si en un lote de pollo (Suponiendo que se maneja por lote) Solo hay 2 pero piden 4 entonces se toma 2 pollos de otro lote, pero en este caso el lote es opcional por lo que se manejara por la fecha de vencimiento, y la manera de manjarlo sera del primero en entrar el primero en ser usado o vendido....

**32. ¿Cuántos días antes del vencimiento debe aparecer la alerta?** ¿Se configura por insumo? Propuesta: mantener alertas de stock mínimo y vencimiento independientes, de modo que ambas puedan aplicar al mismo artículo.

**Respuesta:**  Tu propuesta es perfecta, debera aparecer un mes antes (30 dias) de la fecha de vencimiento 

**33. ¿Se podrá seguir vendiendo mientras se realiza un conteo físico?** ¿El conteo se hace por artículo total o por lote? ¿Quién confirma la diferencia y cómo se asigna a los lotes?

**Respuesta:** El conteo se hace por articulo total, quien confirma la diferencia es la cajera los lotes seram manejados de manera opcional solo sera manejado por fecha de caducidad

**34. ¿Cómo se corrige una entrada, merma o ajuste registrado por error?** Propuesta: conservar la operación y generar una corrección vinculada con motivo, en lugar de borrar el historial.

**Respuesta:** Tu propuesta me encanta, la tomaremos

**35. ¿Habrá devoluciones a proveedores o transferencias de inventario entre sucursales en el MVP?** Son operaciones distintas de las devoluciones de clientes. Si se incluyen, explica quién las registra y confirma.

**Respuesta:** No habra devoluciones a proveedores ni transferencias de inventario entre sucursales en el MVP

**36. ¿Qué necesitas del costo promedio: valor actual del inventario, valor a una fecha pasada o ambos?** La fórmula puede proponerse técnicamente, pero hay que definir si se aceptan compras o ajustes con fechas anteriores y cómo afectan los informes.

**Respuesta:** Si, ambos datos son necesarios para calcular el costo promedio del inventario.

## 6. Caja, turnos y gastos — bloquea el diseño

**37. Si hay dos cajeras simultáneas, ¿cada una usa un cajón de efectivo separado o comparten el mismo?** Diferenciaremos caja física, sesión abierta y usuario responsable según tu operación real.

**Respuesta:** Comparten la misma caja, el resturante por el momento solo tiene una cajera y creo que se quedara asi por un largo tiempo nos conveien deiferenreciar las cajas por sucursal, si es el caso se toma encuentra a que sucursal pertenece cada caja y la sesion abierta de las cajeras de cada sucursal, como seran fisicamente separadas una sucursal de otra, usaran cajas fisicas separas tambien

**38. ¿Una persona puede abrir varias cajas simultáneamente?** ¿Puede registrar operaciones en una caja abierta por otra persona? ¿Todas las ventas, gastos y devoluciones requieren una caja abierta?

**Respuesta:** No, una persona no puede abrir varias cajas simultáneamente. Cada caja debe ser abierta por un solo usuario y solo puede registrar operaciones en la caja abierta por él mismo.

**39. ¿Quién puede cerrar una caja ajena si falta su responsable?** ¿Se conserva tanto el responsable de apertura como quien realizó el cierre?

**Respuesta:** Solo el usuario que realizo la apertura de la caja puede cerrarla, si falta el responsable de apertura, se debe registrar el cierre con el usuario que realizo la apertura y el usuario que realizo el cierre.

**40. ¿Un cierre confirmado puede reabrirse o corregirse?** Propuesta: conservar sus importes y registrar correcciones identificables. ¿Cómo debe destacar el administrador los cierres con diferencia: listado, indicador en inicio o notificación?

**Respuesta:** Un cierre confirmado no puede abrirse nuevamente

**41. ¿Qué pasa con el dinero al cerrar?** ¿Se retira todo, se deja un fondo para el siguiente turno o se registra cuánto se entrega al dueño? ¿El fondo siguiente se introduce manualmente o procede del cierre anterior?

**Respuesta:** El dinero se deja en caja, el dueño se lo lleva en cuanto el tiempo o a que cantidad solo espera a que se junte cierta cantidad y ya con eso

**42. En los movimientos de caja, ¿qué significa «depósito» para el negocio?** Puede ser dinero añadido al cajón o dinero retirado para depositar en banco; necesitamos definir claramente la dirección de cada movimiento.

**Respuesta:** Deposito significa dinero añadido al cajón

**43. ¿Se bloquea un gasto, retiro o devolución si el efectivo disponible resulta insuficiente?** La respuesta original sobre saldo negativo mezcla caja e inventario. El bloqueo de inventario ya está definido; falta la regla del efectivo.

**Respuesta:** Si, si el saldo es insuficiente se bloquea un gasto, retiro o devolucion.

**44. ¿Pueden registrarse gastos de días anteriores?** Si su caja ya está cerrada, ¿se corrige el registro anterior o se registra el egreso en la caja actual indicando la fecha del comprobante?

**Respuesta:** Se registra el egreso en la caja actual indicando la fecha del comprobante

**45. ¿Se permite editar o eliminar gastos confirmados?** ¿Qué ocurre si ya afectaron un cierre? ¿Quién puede corregirlos y con qué motivo?

**Respuesta:** propon tu

## 7. Devoluciones: límites y trazabilidad

**46. ¿Toda devolución debe vincularse a una venta registrada?** Si se aceptan excepciones, describe cuáles y qué datos sustituyen la referencia a la venta.

**Respuesta:** Si una devolucion debe de vincularse a una venta registrada. pero como sera relacionada con la venta??

**47. ¿La devolución parcial se registra seleccionando productos y cantidades o introduciendo un importe libre?** ¿Se puede reembolsar solo una parte del precio de un plato o un componente de un combo?

**Respuesta:** Se puede reembolzar productos bajo el criterio de la cajera, componentes de un plato no lo creo..... digo ya lo a probado o quien sabe que cosas le ha hecho....

**48. ¿Aceptas calcular devoluciones con los precios originales y limitar el acumulado a lo vendido y cobrado?** Esto impide devolver dos veces el mismo importe o cantidad.

**Respuesta:** No es necesario hacer el calculo de devolucion, solo se toma el valor de la transaccion con el cual se registro la venta para hacer la devolucion y ya

**49. ¿Puede devolverse una venta de otro turno, otra caja o sucursal?** ¿Existe un plazo máximo o se deja a criterio de la cajera? El egreso se asignaría a la caja que entrega el efectivo.

**Respuesta:** Solo se puede hacer la devolucion dentro del mismo turno, no se puede hacer la devolucion de una venta de otro turno, otra caja o sucursal

**50. Si se registra una devolución por error, ¿cómo se corrige?** Describe también qué hacer si el reembolso se registró, pero aún no se entregó el dinero.

**Respuesta:* Si se realizo el registro prematuramente, para revertirlo se hace una 2da transaccion anulando la anterior para que el saldo quede igual al momento de hacer la devolucion

## 8. Consumos internos, cortesías e informes

**51. ¿El consumo del personal y las cortesías se registran seleccionando platos y cantidades para aplicar su receta?** ¿Se identifica al beneficiario? ¿También se permiten consumos directos de insumos?

**Respuesta:** Para el consumo del personal si se registra al beneficiario, y tambien se registra el plato que se llego a consumir lo mismo con las corteasias, Si tambien se permiten consumos directos de insumos y de productos tambien, se identifica al beneficiario y se registra el consumo del personal y las cortesías seleccionando platos y cantidades para aplicar su receta.

**52. Confirma el contenido del informe de consumo de insumos.** Propuesta: seleccionar insumo y período y mostrar saldo inicial, entradas, consumo por plato/variante/combo/extra, consumos del personal, cortesías, mermas, ajustes y saldo final, con responsables. ¿Qué más necesitas y puede verlo la cajera para todos los turnos de su sucursal?

**Respuesta:** acepto la propuestas, el que puede ver esto es la cajer y el dueño del lugar

**53. ¿Una jornada termina a medianoche o al cerrar la operación del restaurante?** Ejemplo: una venta a las 00:30 pertenece al día calendario nuevo o a la jornada iniciada la tarde anterior. Esto afecta reportes y números de orden.

**Respuesta:** Una jornada termina al hacer el cierre de caja, el luger tiene horarios irregulares aveces cierra a las 23 otras a las 00 y otras ni abre jajajajaja

**54. ¿Aceptas usar explícitamente la zona horaria America/La_Paz para la operación comercial, aunque el servidor tenga otra configuración?** El formato visual DD-MM-YYYY ya está definido.

**Respuesta:** acepto la zona horaria America/La_Paz para la operación comercial, aunque el servidor tenga otra configuración 

**55. ¿Cuándo se asigna el número de orden: al crear el pedido o al cobrar?** ¿Se aceptan huecos si se descarta un pedido? ¿Cómo deben verse sucursal y jornada junto al número para distinguir órdenes repetidas entre días?

**Respuesta:** al cobrar, se aceptan huecos si se descarta un pedido, se debe de ver el nombre de la sucursal y la jornada sera la fecha y hora del pedido, asi no se ven repetidos

**56. Confirma las cifras de los informes financieros.** Propuesta: ventas brutas; devoluciones del período; ventas netas = ventas brutas − devoluciones; resultado estimado = ventas netas − gastos registrados. Fondos iniciales y aportes del dueño se muestran como movimientos de efectivo, sin contarlos como ventas. ¿Hay alguna excepción?

**Respuesta:** Sobre los informes financieros, quisiera emitir los 5 estados financieros y manejar un libro diario de tres columnas, uno para cada sucursal y tambien los 5 estados financieros por sucursal

**57. ¿Qué reportes son obligatorios en la primera entrega y cuáles pueden venir después?** Indica si todos requieren PDF, Excel y gráficos desde el inicio. ¿El comprobante interno de una venta debe descargarse aunque no haya impresora?

**Respuesta:** Un reportes de ventas por rango de fechas o diario, En que fecha fue generado y por cual persona fue generado

| Un indicador | Valor |
| --- | --- |
| Ventas brutas |  |
| Ventas netas |  |
| Total |  |

| vemtas por dia| odenes | total |
| --- | --- | --- |
| fecha | N° de ordenes | Total en Bs|

| Pagos por metodo (Neto)| cantidad | total neto |
| --- | --- | --- |
| Pago en efectivo|  |
| Pago por QR|  |
| Consumo Personal|  |

| Top productos | cantidad | total |
| --- | --- | -- |
|Pollo broster |  |  |
|Combo sips 2|  |  |
| Pollo a la canaste |||


Consumo Personal sin cargo

| Fecha | Personal | CI | Orden | Productos |
| --- | --- | --- | --- | --- |



Y al final un extracto de las ventas por sucursal

## 9. Sucursales, usuarios y permisos

**58. ¿Menú, recetas, precios, proveedores y categorías se comparten entre sucursales o pueden diferir?** El inventario por sucursal ya está confirmado.

**Respuesta:** Si se comparten entre sucursales, sin embargo una sucursal puede tener recetas, precios, proveedores y categorías diferentes a las de otras sucursales.

**59. ¿Un usuario puede trabajar en varias sucursales?** ¿Elige una al entrar? ¿El administrador necesita consultar resultados consolidados y por sucursal?

**Respuesta:** Si, un usuario puede trabajar en varias sucursales. Ingresa a la sucursal asignada(La asignacion lo hace el dueño) y el administrador puede consultar resultados consolidados y por sucursal.

**60. Completa los permisos de la cajera que no están suficientemente precisos.** Indica si puede administrar recetas, unidades y equivalencias, proveedores, categorías, mínimos de stock y opciones del menú; y si puede consultar inventario y consumos de turnos de otras personas. La administración de usuarios y configuración general sigue reservada al administrador.

**Respuesta:** Si puede administrar recetas, unidades y equivalencias, proveedores, categorías, mínimos de stock y opciones del menú; y si puede consultar inventario y consumos de turnos de otras personas.

**Nota:** En el sistema se debe de acoplar permisos por usuarios modulares, me dejo entender es decir, a este usuario le vamos a dar permiso al modulo de ventas, generacion de reportes e inventarios, pero al dia siguiente, es necesario un nuevo rol denominado supervisor, que tenga acceso solo al inventario, despues se quiere crear un nuevo rol denominado cocinero, y solo este debera de tener acceso al modulo de recetas, quien puede revocar, dar permisos o modificar los permisos de un rol para los modulos es el administrador
Eso es posible?? dime que si Permisos por usuarios y modulares

**61. ¿La recuperación de acceso la realiza el administrador restableciendo la contraseña o habrá recuperación automática?** ¿Es necesario recuperar también el nombre de usuario? ¿Cómo se crea el primer administrador?

**Respuesta:** La recuperación de acceso la realiza el administrador restableciendo la contraseña. No es necesario recuperar también el nombre de usuario. El primer administrador se crea al iniciar el sistema. La contraseña de recuperacion sera un hash, el personal puede cambiar su contraseña si quiere despues

**62. ¿Después de cuántos minutos de inactividad se cierra sesión?** ¿Se conserva el pedido en curso? ¿Desactivar un usuario debe cerrar inmediatamente sus sesiones abiertas?

**Respuesta:** La sesion se cierra despues de 30 minutos de inactividad. Se conserva el pedido en curso. Desactivar un usuario debe cerrar inmediatamente sus sesiones abiertas.

## 10. Alcance, archivos y puesta en marcha

**63. ¿La importación Excel del MVP incluye solo menú o también variantes, recetas e inventario inicial?** ¿Debe rechazar todo el archivo ante errores o importar las filas válidas? ¿Cómo identifica duplicados?

**Respuesta:** La importación Excel del MVP incluye solo menú, variantes, recetas e inventario inicial. Debe rechazar todo el archivo ante errores. Identifica duplicados por el campo de nombre. hay que generar una plantilla para que el personal pueda importar los datos.

**64. ¿Cuántas imágenes o comprobantes se permiten por registro y de qué tamaño máximo?** Los comprobantes JPG, PNG y PDF y las fotos en el servidor ya están definidos. Puedes delegar los límites técnicos.

**Respuesta:** Se perimite hasta un maximo de 3 imagenes en un comprobante, solo imagnes, internamente lo vamos a convertir a .webp, las imagenes subidas seran de un tamaño maximo de 10 mb por archivo.

**65. Para respaldos diarios, ¿cuánto tiempo deben conservarse y dónde se guardarán fuera del servidor principal?** ¿Se incluirán base de datos, fotos y comprobantes? ¿Quién verificará que puedan recuperarse?

**Respuesta:** a definir, aun no esta en produccion

**66. ¿Se guardará indefinidamente el historial de ventas, caja e inventario o habrá una política de archivo?** ¿Quién puede consultar períodos antiguos?

**Respuesta:** El historial de ventas se guardara anualmente, quien puede consultar los archivos antiguos sera el dueño o el usuario al que se haya otorgado el permiso.

**67. ¿Qué incluye exactamente la primera entrega utilizable y cuál es la fecha objetivo vigente, con año?** El documento menciona el 5 de noviembre, pero falta ligar esa fecha a un alcance concreto.

**Respuesta:** La primera entrega utilizable incluye menú con precios, recetas, equivalencias, stock inicial, proveedores, usuarios y fondos de caja. La fecha objetivo vigente es el 5 de noviembre de 2026

**68. ¿Qué datos reales estarán disponibles para iniciar?** Menú con precios, recetas, equivalencias, stock inicial, proveedores, usuarios y fondos de caja. Indica quién los preparará y validará.

**Respuesta:** El menu sin precios por el momento, solo eso y algunas recetas nada mas

## 11. Especificaciones técnicas que debe completar el diseño

Estas tareas corresponden al diseño e implementación. No necesitas resolverlas personalmente; puedes añadir restricciones.

- Modelo de datos con entidades, relaciones, obligatoriedad, unicidad y alcance por sucursal.
- Estados y transiciones de pedidos, ventas, pagos, devoluciones, sesiones de caja y conteos.
- Registro atómico de venta, pagos, consumo y movimientos: una operación incompleta no debe dejar datos parciales.
- Control de concurrencia: dos cajas no pueden consumir la misma última unidad; tampoco registrar movimientos silenciosamente sobre una caja cerrada.
- Idempotencia de operaciones: reintentar tras una desconexión o pulsar dos veces no duplica ventas, pagos, gastos, ajustes o devoluciones.
- Consulta del resultado de una operación cuya respuesta se perdió durante una falla de red.
- Política de precisión y redondeo monetario y de cantidades; conversiones compatibles y conservación de equivalencias históricas.
- Protección frente a cambios de precio o receta entre visualización y confirmación, según las respuestas del negocio.
- Asignación de lotes, valoración de inventario y conservación del consumo efectivo por venta.
- Matriz de permisos por acción y sucursal; restricciones aplicadas en servidor.
- Política de corrección de operaciones confirmadas y conservación de referencias históricas a productos o usuarios archivados.
- Contrato OpenAPI: operaciones, esquemas, validaciones, errores, filtros, paginación y autenticación.
- Migraciones, configuración por entorno y procedimiento de instalación inicial.
- Sesiones, renovación, expiración, recuperación de acceso y desactivación de usuarios.
- Almacenamiento y acceso autorizado a imágenes y comprobantes; validación de archivos.
- Definición de consultas y fórmulas de cada reporte, con plantillas JasperReports y exportaciones requeridas.
- Procedimientos de respaldo y restauración; la meta de disponibilidad permanece pospuesta.
- Adaptación de la plantilla Vue/Vite/TypeScript/Turbo al dominio del restaurante.

**Restricciones o preferencias adicionales:**

## 12. Escenarios que deberán convertirse en criterios de aceptación

Una vez respondidas las preguntas, cada escenario tendrá datos iniciales, pasos y resultado esperado. Esta lista no agrega decisiones de negocio por sí sola.

1. Venta simple con descuento exacto de insumos y registro del cobro.
2. Venta con variante, combo, extra y modificación temporal; la siguiente venta conserva la receta habitual.
3. Venta bloqueada por un insumo insuficiente, sin registros parciales.
4. Dos cajeras intentan consumir la última porción disponible.
5. Reintento de confirmación tras una desconexión sin duplicación.
6. Cambio de precio o receta con un pedido pendiente, según la regla aprobada.
7. Compra vinculada a inventario, gasto y caja sin duplicar el egreso.
8. Consumo distribuido entre lotes y tratamiento de lotes vencidos o sin vencimiento.
9. Conteo físico con diferencias y operaciones concurrentes según la política elegida.
10. Consumo del personal y cortesía que descuentan insumos sin aumentar ingresos.
11. Pago mixto con suma validada y cobro QR confirmado manualmente.
12. Devolución parcial de una venta QR: salida en efectivo, inventario sin reposición y límite de devolución acumulada.
13. Devolución o gasto con efectivo insuficiente, según la regla aprobada.
14. Cierre con diferencia, motivo obligatorio e identificación del responsable para el administrador.
15. Varias cajas abiertas con movimientos asignados correctamente.
16. Corrección de una operación confirmada sin perder trazabilidad.
17. Acceso de una cajera limitado a los datos y acciones autorizados.
18. Reporte que explica dónde se consumió un insumo durante la ausencia de una cajera.
19. Reportes de jornada que cruza medianoche y devoluciones de ventas de otro período.
20. Importación con duplicados o errores, según la política aprobada.
21. Persistencia tras reinicio y restauración desde un respaldo con archivos asociados.

## 13. Correcciones del documento original después de responder

- Actualizar la sección 3 y los próximos pasos según la estructura real del repositorio; eliminar referencias contradictorias al movimiento del backend.
- Reflejar la tecnología de frontend ya elegida en todas las secciones.
- Corregir la pregunta 31 de la sección 9: separar stock negativo de efectivo insuficiente.
- Actualizar las respuestas 59 y 60 para que no remitan a devoluciones todavía indefinidas.
- Eliminar la afirmación de que la respuesta 33 está vacía.
- Alinear el resumen de recetas con las modificaciones temporales y el consumo efectivo.
- Alinear las referencias a movimientos de devolución con la decisión de no reponer inventario.
- Resolver la regla de precios sin dar por aprobada una interpretación del asistente.
- Incorporar un glosario: pedido, venta, pago, devolución, caja física, sesión, jornada, lote, receta, porción, consumo y ajuste.
- Convertir respuestas en reglas identificables y criterios de aceptación; mantener el cuestionario como antecedente.
- Ordenar las fases por dependencias: permisos, sucursales y persistencia antes de operaciones; una primera venta completa requiere catálogo, consumo de inventario y caja.
- Separar explícitamente alcance de primera entrega, ampliaciones futuras y decisiones delegadas al diseño técnico.
