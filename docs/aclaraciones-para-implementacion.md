# Aclaraciones para implementar Yaps

> Consolidado en el [plan de implementación por etapas](plan-implementacion-por-etapas.md). Confirmaciones posteriores: el pedido en edición es un borrador sin crédito; productos elegibles devueltos en condiciones aceptables sí reponen stock, con excepciones por producto; la revocación individual prevalece sobre permisos del rol. I05/pregunta 12 permanece pendiente.

Fecha: 5 de noviembre de 2026.

Revisión de [alcance](alcance-proyecto-restaurante.md) y [respuestas pendientes](dudas-y-especificaciones-pendientes.md). Este documento reúne decisiones aún ambiguas; no reemplaza las respuestas anteriores. Las recomendaciones son propuestas, no decisiones aprobadas.

Puedes responder debajo de cada pregunta con tu explicación, «acepto la propuesta» o «propón tú». Conviene resolver primero la sección 1.

## 1. Usuarios, roles y permisos — prioridad

Un usuario es una persona; un rol agrupa permisos; un permiso autoriza una acción. La sucursal determina sobre qué datos puede actuar. Por ejemplo, Ana tiene el rol Supervisor en la sucursal Centro y puede consultar inventario, pero no ajustar cantidades.

### P01. ¿Permisos mediante roles o también excepciones por persona?

Tus ejemplos se pueden resolver creando roles y asignándolos a usuarios. ¿Necesitas además darle o quitarle un permiso a una persona sin modificar su rol?

**Propuesta:** empezar solo con roles. Si las excepciones individuales son imprescindibles, definir si permiten agregar permisos, quitarlos o ambas cosas, y qué regla prevalece.

**Respuesta:** Si se necesita darle o quitarle un permiso a una persona sin modificar su rol, se puede crear una excepción individual para esa persona y sucursal específica.

### P02. ¿Cuántos roles puede tener una persona por sucursal?

Ejemplo: Ana podría ser Cajera y Supervisora en Centro, pero solo Cocinera en otra sucursal.

**Propuesta:** un rol por usuario y sucursal en la primera versión; el rol puede reunir todas las acciones necesarias. Si necesitas varios, sus permisos se sumarían.

**Respuesta:** acepto la propuesta

### P03. ¿Cómo se selecciona la sucursal de trabajo?

Ya confirmaste que una persona puede trabajar en varias, pero también que ingresa a la asignada por el dueño. ¿El dueño asigna varias y la persona elige al entrar, o existe una sola asignación activa que el dueño cambia?

**Propuesta:** elegir entre las autorizadas; impedir cambiar de sucursal mientras tenga caja abierta.

**Respuesta:** Solo el administrador selecciona a cual sucursal debe de ir el personal, la apertura y cierre de caja solo se puede hacer en la sucursal asignada.

### P04. ¿Aceptas permisos por acción dentro de cada módulo?

Acceder al módulo Inventario no tiene que permitir modificar existencias.

| Módulo | Acciones propuestas para separar |
| --- | --- |
| Menú | Consultar, editar productos, cambiar precios, marcar agotados |
| Recetas | Consultar, crear y modificar |
| Inventario | Consultar, registrar entradas, registrar mermas, confirmar ajustes |
| Ventas | Consultar, cobrar, devolver |
| Caja | Abrir, cerrar propia, cerrar ajena, registrar retiros |
| Gastos | Consultar, registrar, corregir |
| Reportes | Consultar, exportar, consultar históricos, consolidar sucursales |
| Usuarios y roles | Administrar usuarios, asignar roles, modificar permisos |

¿Qué acciones añadirías o separarías? Los roles serán administrables; el catálogo de acciones disponibles se incorporará mediante desarrollo.

**Respuesta:** Me gusta tu propuesta por el momento me quedo conforme con lo que me muestras aqui

### P05. ¿Qué significa que el cocinero acceda a recetas?

¿Solo consulta ingredientes e instrucciones o también puede cambiar recetas? Lo mismo para el supervisor: ¿consulta inventario o registra entradas, mermas y ajustes?

**Propuesta:** ambos empiezan con consulta; el administrador habilita las demás acciones cuando corresponda.

**Respuesta:** tu propuesta me gusta, en el caso del cocinero el deberia de añadir las recetas....

### P06. ¿Quién administra equivalencias y unidades?

La respuesta 25 reserva las equivalencias al dueño, mientras la 60 permite a la cajera administrar unidades y equivalencias. ¿Cuál regla debe aplicarse?

**Respuesta:** Los dos puede hacer este proceso

### P07. ¿Puede haber varios administradores?

¿Todos tienen acceso a todas las sucursales y pueden crear otros administradores, o esas atribuciones pertenecen exclusivamente al dueño?

**Propuesta:** proteger al último administrador activo para que no pueda quedar eliminado, desactivado o sin permisos de administración.

**Respuesta:** Puede haber varios administradores activos. Cada administrador con `roles.administrar` puede gestionar usuarios, roles y permisos de todas las sucursales desde cualquiera de ellas. Los permisos de operación (por ejemplo caja o ventas) siguen aplicándose por sucursal asignada.

### P08. ¿Cuándo debe aplicarse un cambio de permisos?

La desactivación inmediata ya está confirmada. ¿Revocar un rol, un permiso o una sucursal también debe afectar la siguiente petición de una sesión abierta?

**Propuesta:** sí; conservar el borrador del pedido, pero impedir que complete acciones para las que ya no tiene permiso. Registrar quién cambió los permisos, cuándo y cuáles cambió.

**Respuesta:** Tomare tu propuesta.

### P09. ¿Cómo se restablece la contraseña?

Un hash es el valor interno almacenado, no una contraseña que la persona pueda utilizar. ¿Aceptas que el administrador entregue una contraseña temporal y que el usuario deba cambiarla en el siguiente ingreso?

**Propuesta:** contraseña temporal, cambio obligatorio y revocación de sesiones anteriores. El primer administrador se crea una sola vez durante la instalación, con credenciales configuradas de forma segura.

**Respuesta:** Tomare tu propuesta.

### P10. ¿Se permiten sesiones simultáneas?

¿Una persona puede ingresar desde computadora y teléfono al mismo tiempo? Los 30 minutos de inactividad ya están acordados: ¿deben contarse por dispositivo?

**Propuesta:** permitir varias sesiones, con inactividad independiente; desactivar al usuario invalida todas. La restricción de una caja abierta por persona sigue vigente.

**Respuesta:** Tomare tu propuesta.

## 2. Caja, pedidos y ventas

### N01. ¿Quién puede cerrar una caja ajena excepcionalmente?

La respuesta 39 permite solo al responsable cerrar, pero también contempla otro usuario de cierre.

**Propuesta:** únicamente quien tenga el permiso de cierre ajeno, inicialmente el administrador, con motivo obligatorio y conservación de ambos responsables.

**Respuesta:** Tomare tu propuesta. Este permiso debe de ser otorgado por el administrador, que usuarios pueden hacer cierre de caja...

### N02. ¿Qué pasa con la caja si su responsable es desactivado o pierde permisos?

**Propuesta:** bloquear nuevas operaciones de esa persona y permitir al administrador cerrar la caja mediante el procedimiento excepcional. No cerrar automáticamente ni inventar un conteo de efectivo.

**Respuesta:** Tomare tu propuesta.

### N03. ¿Cómo se libera una reserva de un pedido abandonado?

Ya se reserva inventario al crear el pedido y se libera al descartarlo. Falta decidir qué ocurre si cierran el navegador, vence la sesión o termina la jornada.

**Propuesta:** conservar el borrador al vencer la sesión, pero liberar su reserva tras un plazo configurable; al retomarlo, volver a comprobar disponibilidad. ¿Qué plazo resulta adecuado?

**Respuesta:** Tomare tu propuesta. ¿Qué plazo resulta adecuado? 10 minutos

### N04. ¿Qué receta conserva un pedido pendiente si cambia la receta del catálogo?

La respuesta 18 explica que no se modifica después de preparar, pero no resuelve el cambio mientras sigue pendiente de pago.

**Propuesta:** conservar la versión usada al crear el pedido y sus consumos reservados; los pedidos nuevos usan la versión nueva.

**Respuesta:** En esta ocacion, no existe el estado pendiente de pago el modelo de negocio el lugar es, hacer el pedido pagar y esperar el pedido, se paga en el mismo momento en caja.

### N05. ¿Cómo se registran los retiros del dueño entre cierres y aperturas?

El efectivo queda en el cajón y el dueño lo retira cuando lo necesita. ¿Puede retirarlo con la caja cerrada? ¿Quién lo registra y cómo se determina el fondo de la siguiente apertura?

**Propuesta:** registrar importe, responsable y momento de cada retiro; contar físicamente el fondo al abrir y explicar diferencias respecto al saldo esperado.

**Respuesta:** Tomare tu propuesta. Registrar importe, responsable y momento de cada retiro; contar físicamente el fondo al abrir y explicar diferencias respecto al saldo esperado.

### N06. ¿Qué operaciones requieren caja abierta?

¿Confirmamos que ventas, devoluciones, gastos y retiros requieren una caja abierta? La respuesta 38 define al responsable, pero no responde esta parte. Las entradas de inventario sin pago podrían registrarse sin caja.

**Respuesta:** confirmo que ventas, devoluciones y gastos necesitan una caja abierta. para el tema de los retiros del dueño se debe de hacer con la caja cerrada, y las entradas de inventario pueden quedar registradas sin caja.

### N07. ¿Aceptas limitar las devoluciones a lo vendido y aún no devuelto?

Usaremos el precio original, como indicaste. Aun así, hay que impedir devolver dos veces la misma unidad o superar el importe cobrado. ¿La devolución parcial siempre selecciona productos completos y cantidades, sin importes libres?

**Respuesta:** La devolucion parcial aplica al criterio de la cajera, te doy un ejemplo, un cliente pide un pollo broster con un refresco de 2L, el cliente se arrepiente y decide devolver el refresco, entonces la devolucion aplica al refresco, bajo el criterio de la cajera, si el refresco ya esta abierto o fue consumido no se puede hacer la devolucion por eso dejamos a criterio de la cajera, y el pollo broster no se puede devolver....

### N08. ¿Cómo corregimos gastos y devoluciones erróneas?

**Propuesta para gastos, cuyo diseño delegaste:** conservar el original y registrar una reversión vinculada con motivo y permiso específico. Si la caja original está cerrada, no alterar su cierre; distinguir una corrección de registro de un movimiento real de efectivo.

Para revertir una devolución: ¿solo se permite si no se entregó el dinero o si este efectivamente regresó al cajón? Una reversión no debe aumentar el efectivo esperado cuando el dinero sigue en manos del cliente.

**Respuesta:** Solo se permite cuando el dinero no salio del cajon o retorno al cajon con el mismo monto, una reversion no debe aumentar el efectivo esperado cuando el dinero sigue en manos del cliente.

## 3. Inventario y alcance

### I01. ¿Se registrarán costos de compra?

La respuesta 29 excluye costos y transporte; la 36 pide valoración actual e histórica. Para calcular costo promedio necesitamos costos de entrada.

**Propuesta:** si no se registrarán costos, dejar la valoración monetaria fuera de la primera entrega y controlar cantidades y consumos. ¿Cuál opción corresponde?

**Respuesta:** Tomare tu propuestas, solo manejar cantidades y consumos.

### I02. ¿Aceptas separar existencias por fecha de vencimiento internamente?

No hace falta que el proveedor entregue un número de lote. Pero si llegan diez unidades que vencen en diciembre y otras diez en enero, necesitamos conservar ambas cantidades por separado para bloquear solo las vencidas.

**Propuesta:** agrupar internamente cada recepción y vencimiento, manteniendo opcional el número de lote del proveedor. Mantener el consumo por orden de entrada que ya elegiste, excluyendo existencias vencidas.

**Respuesta:** Tomare tu propuestas, agrupar internamente cada recepción y vencimiento, manteniendo opcional el número de lote del proveedor. Mantener el consumo por orden de entrada que ya elegiste, excluyendo existencias vencidas.

### I03. ¿Puede venderse durante un conteo físico?

Ya definiste conteo por artículo y confirmación por la cajera. Falta decidir si la operación continúa mientras cuenta.

**Propuesta para comenzar:** pausar movimientos de los artículos contados durante la confirmación del conteo, o efectuarlo fuera del horario de ventas. ¿Es viable en el restaurante?

**Respuesta:** Tomare tu propuestas, pausar movimientos de los artículos contados durante la confirmación del conteo. Efectuarlo fuera del horario de ventas no es lo adecuado, el trabajo se realiza en la jornada laboral y el horario de ventas abarca toda la jornada asi que pedir que se queden despues de su jornada no es lo justo

### I04. ¿Cómo representaremos preparación, rendimiento y mermas sin medidas exactas?

Necesitamos ejemplos reales: cuánto pollo entero entra y qué presas salen para espiedo; cómo cuentan porciones obtenidas; cómo estiman arroz preparado y sobrantes sin balanza.

**Propuesta:** definir unidades operativas que puedan contar y distinguir cantidades estimadas de medidas reales. Evitar descontar la misma materia prima al preparar y otra vez al vender.

**Respuesta / ejemplos:** Para el espiedo, ingresa un pollo entero a la espiedera y se calcula la venta por pollo es decir, se vencion medio pollo o cuarto pollo, las porcines obtenidas los cuentan por platos, es decir de una tanda de arroz salio 10 platos.... lo mismo para el fideo, las guarniciones se estiman por plato es decir una tanda de 15 platos de arroz y otra guarnicion de 15 platos de fideo, y asi

### I05. ¿Qué opciones y sustituciones reales admite cada plato?

La respuesta 12 sigue pendiente. Basta comenzar con dos o tres ejemplos completos: variantes, acompañamientos, extras, precios y combinaciones prohibidas. Esto define el formulario y las recetas del pedido.

**Respuesta / ejemplos:** Pendiente por falta de información, confirmado por el usuario. Corresponde a la pregunta 12 del documento de dudas y especificaciones pendientes. No asumir combinaciones, sustituciones ni incompatibilidades hasta contar con ejemplos reales. Este pendiente no impide avanzar con usuarios, permisos, sucursales y demás fundamentos del sistema.

### I06. ¿Cómo se comparten y personalizan los catálogos entre sucursales?

La respuesta 58 dice que se comparten, pero también que pueden ser diferentes. ¿Una sucursal copia el catálogo y lo modifica independientemente o hereda cambios generales salvo sus excepciones?

**Propuesta:** catálogo común de productos, con precio, disponibilidad y receta configurables por sucursal. Definir por separado si proveedores y categorías son globales.

**Respuesta:** conviene definir por separado, para cada sucursal

### I07. ¿Los estados financieros y el libro diario pertenecen a la primera entrega?

Amplían el alcance de los reportes operativos. ¿Qué cinco estados necesitas exactamente y qué significa «libro diario de tres columnas» en tu formato? También falta conciliar este objetivo con excluir costos y compras pagadas por el dueño.

**Propuesta:** separar esta ampliación y empezar con ventas, caja, gastos, existencias y consumo por insumo.

**Respuesta:** en este caso los 5 estafos financieron quedan relegados a otra implementacion

### I08. ¿Qué debe quedar utilizable en la primera entrega y con qué datos?

La respuesta 67 enumera principalmente datos de configuración; el objetivo original incluye ventas, inventario y caja. Solo tienes parte del menú y algunas recetas.

¿La primera entrega será una configuración inicial o debe permitir abrir caja, cobrar, descontar insumos y cerrar? ¿Quién aportará precios, cantidades de recetas y stock inicial, y cuál es la fecha viable?

**Respuesta:** Lo dejo a tu criterio

### I09. ¿Qué significa guardar el historial «anualmente»?

¿Se conserva todo y se consulta por año, se archiva al finalizar cada año o se elimina después de un año?

**Propuesta:** conservar el historial y filtrar por año; restringir su consulta mediante permiso sin borrarlo automáticamente.

**Respuesta:** se archiva despues de un año, no se elimina nada

## 4. Correcciones documentales que no requieren repetir respuestas

- Unificar precios: la respuesta 08 establece conservarlos al crear el pedido; corregir el resumen que propone actualizarlos antes del cobro.
- Actualizar la estructura del repositorio: el backend ya está en `backend/`.
- Adelantar usuarios, permisos, sucursales y persistencia antes de operaciones de negocio.
- Mantener las decisiones confirmadas: devoluciones en efectivo y dentro del mismo turno, sin reposición de alimentos; caja cerrada no se reabre; pagos completos; zona horaria `America/La_Paz`.
- Documentar que crear roles no crea funcionalidades nuevas: los permisos corresponden a acciones implementadas en el backend.
- Mantener como tareas técnicas el modelo de datos, transacciones, concurrencia, idempotencia, validación de archivos y pruebas de autorización. No necesitas elegir su implementación interna.
- Completar respaldos y restauración antes de producción; esa decisión ya quedó expresamente pospuesta.

## 5. Comprobaciones de permisos que deberán probarse

1. Un usuario sin permiso de venta no puede cobrar aunque llame directamente a la API.
2. Un supervisor con consulta no puede ajustar existencias.
3. Cambiar el identificador de sucursal o registro no permite acceder a datos ajenos.
4. La desactivación bloquea todas las sesiones abiertas.
5. Revocar permisos afecta sesiones existentes según la regla acordada.
6. Un usuario común no puede asignarse roles ni modificar sus propios permisos.
7. No se puede dejar al sistema sin administrador activo.
8. Los cambios de roles y permisos conservan un historial identificable.
9. Los reportes, exportaciones y archivos respetan los mismos permisos y límites de sucursal.

Estos escenarios son criterios propuestos para validar el diseño; se ajustarán con tus respuestas.
