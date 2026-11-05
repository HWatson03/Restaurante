# Alcance del sistema de restaurante

> Documento de antecedentes. Para el orden de ejecución y las decisiones posteriores consolidadas, consultar el [plan de implementación por etapas](plan-implementacion-por-etapas.md), que prevalece sobre las contradicciones históricas de este documento.

## 1. Propósito

Definir el alcance funcional y técnico de un sistema para un restaurante de comida rápida, empezando por el backend. El sistema debe permitir administrar el menú, registrar ventas y gastos, y mantener un inventario persistente con historial de movimientos.

Este documento consolida las decisiones conocidas para el MVP. Las decisiones todavía abiertas se identificarán explícitamente en la sección de próximos pasos.

## 2. Decisiones conocidas

- El sistema expondrá una API REST versionada según las necesidades del sistema.
- El repositorio será un **monorepo** con backend y frontend separados.
- El backend será el foco inicial; la interfaz se desarrollará en su propia carpeta.
- La aplicación actual está basada en Java 21 y Spring Boot, con Spring Data JPA, Spring Security y PostgreSQL configurado como dependencia.
- No se cuenta actualmente con una pasarela de pagos. El sistema debe poder registrar ventas y su forma de pago sin procesar pagos en línea.
- Menú, inventario y movimientos deben persistir en una base de datos; las existencias no deben reiniciarse al día siguiente ni al reiniciar el servidor.
- Se requiere crear y editar platos con nombre, descripción y precio.

## 3. Estado observado del repositorio

En el momento de redactar este documento existen las carpetas vacías `../backend` y `../frontend`. El proyecto Spring Boot sigue en la raíz: allí están `../backend/pom.xml`, `mvnw` y `../backend/src`. Por tanto, ya hay intención de separar las áreas, pero el backend todavía no está dentro de `../backend`.

La estructura propuesta es viable. Para completar la separación, se recomienda mover los archivos Java/Maven a `../backend`, dejar `../frontend` para la aplicación de interfaz y conservar documentación y archivos comunes en la raíz. Conviene acordar los nombres en minúscula (`backend/`, `frontend/`) antes de mover archivos para evitar diferencias de mayúsculas entre sistemas operativos.

```text
restaurante/
├── backend/                 # API REST Spring Boot
│   ├── pom.xml
│   ├── mvnw
│   └── src/
├── frontend/                # Aplicación web (tecnología por decidir)
├── docs/                    # Alcance, decisiones y guías
├── infra/                   # Docker/compose y despliegue (si se adopta)
├── .gitignore
└── README.md
```

No se propone todavía un framework de frontend, autenticación concreta ni estrategia de despliegue: son decisiones por confirmar. El contrato OpenAPI de la API puede servir como frontera clara entre ambos proyectos.

### Infraestructura backend incorporada

Se añadió una base inicial de seguridad y operación inspirada en los patrones generales de UniTaxi, adaptada al backend de restaurante: JWT Bearer sin estado, BCrypt, principal con rol, auditoría JPA reutilizable, configuración sensible por entorno, CORS de lista permitida y logs rotativos. No se copiaron datos, secretos ni lógica de negocio de UniTaxi.

Esto todavía no constituye autenticación de usuario lista para operar: faltan el modelo de usuario, endpoints de login/renovación, reglas definitivas de roles, migraciones y decisiones de sesiones. La configuración exige `JWT_SECRET` (mínimo 32 bytes) y el proyecto valida el esquema existente; ver [backend/README.md](../backend/README.md) y [.env.example](../.env.example). El empaquetado Maven se compiló sin ejecutar pruebas.

## 4. Objetivos del producto

1. Mantener un menú editable y consultable.
2. Controlar productos e insumos con cantidades persistentes y trazabilidad.
3. Registrar ventas sin depender de cobro en línea.
4. Relacionar platos, variantes y combos con recetas para descontar existencias automáticamente.
5. Registrar gastos y consultar resúmenes básicos de ingresos y egresos.
6. Dar al frontend una API REST documentada, validada y estable.

## 5. Propuesta de módulos backend

### 5.1 Menú y catálogo

- Crear, consultar, actualizar y archivar platos.
- Datos iniciales: nombre, descripción, precios configurados, disponibilidad e imagen almacenada en el servidor.
- Al registrar una venta, guardar el precio vigente configurado en el menú y el importe calculado para cada línea como fotografía de esa venta. No se requiere un historial de cambios de precios en el catálogo.
- Permitir categorías, variantes y combos. Las variantes son opciones del plato y pueden tener precio y receta propios; las elecciones obligatorias del combo también afectan la receta. Extras y sustituciones se administran como opciones con su consumo de inventario.

### 5.2 Inventario

- Administrar artículos con unidad de medida, existencia actual y mínimo opcional.
- Registrar entradas, salidas, ajustes y consumos asociados a ventas.
- Consultar saldo e historial por artículo y período.
- Persistir cada operación en la base de datos.
- Guardar saldo y movimiento dentro de una transacción para evitar inconsistencias.
- Bloquear salidas que dejarían el saldo negativo y avisar qué artículo no tiene cantidad suficiente.

### 5.3 Recetas y consumo

- Configurar componentes y cantidades por plato, variante y combo para descontar inventario automáticamente.
- Calcular el consumo al completar una venta, usando las unidades y conversiones configuradas.
- Rechazar la venta completa si no hay stock suficiente y avisar qué insumo falta.
- Mantener una referencia a los movimientos generados por cada venta y devolución.
- Mantener versiones de las recetas para que una venta conserve la fórmula vigente al momento de realizarse.

### 5.4 Ventas y caja

- Registrar una venta con productos, variantes, combos o artículos individuales. El servidor obtiene los precios vigentes del menú y calcula el total; la venta conserva esos importes como fotografía histórica.
- Registrar uno o varios pagos por venta, permitiendo dividir el total entre efectivo y QR. Para efectivo, basta registrar que el pago se completó; no se guardan el monto entregado ni el cambio.
- No procesar ni almacenar datos de tarjetas mientras no exista integración autorizada con un proveedor.
- Consultar ventas por fecha, estado, cajero, número de orden, producto y forma de pago.
- Gestionar devoluciones completas o parciales como operaciones distintas a una anulación; la devolución parcial queda a criterio de la cajera según el producto. Toda devolución se reembolsa en efectivo, exige descripción del motivo y no repone alimentos preparados al inventario.
- Abrir y cerrar caja por turno, registrar fondo inicial y movimientos de efectivo, calcular el efectivo esperado y compararlo con el contado. Se permite cerrar con diferencia si se registra el motivo; el administrador puede identificar el cierre y quién lo realizó.
- Al confirmar el pago, consultar los precios vigentes y mostrar el total actualizado antes de completar el cobro. La venta conserva los importes confirmados como fotografía histórica.

### 5.5 Gastos e informes

- Registrar gastos con importe, fecha, categoría y descripción.
- Consultar ventas, gastos y diferencia en un período.
- Registrar gastos de sucursal en efectivo; estos reducen el efectivo esperado de la caja correspondiente. Los pagos QR son ingresos de ventas y no se usan para egresos.
- Registrar devoluciones en los ingresos del día en que se procesan.
- Considerar estos resultados como control operativo; requisitos contables/fiscales deben aclararse por separado.

### 5.6 Usuarios, permisos y auditoría

- Incluir inicialmente los roles Administrador y Cajera, con administración de roles y permisos por módulo para permitir crear nuevos roles más adelante.
- Restringir operaciones por permisos asignados al rol y sucursal correspondiente.
- Usar la auditoría JPA existente para registrar quién creó o modificó cada entidad y cuándo.
- No guardar contraseñas en texto plano; decidir el mecanismo de autenticación antes de producción.

## 6. Principios de API REST

- Prefijo versionado sugerido: `/api/v1`.
- Recursos expresados como sustantivos, por ejemplo `/api/v1/platos`, `/api/v1/inventario`, `/api/v1/ventas` y `/api/v1/gastos`.
- Usar métodos HTTP coherentes (`GET`, `POST`, `PUT`/`PATCH`, `DELETE` solo cuando borrar sea seguro; preferir archivar para datos referenciados).
- Validar entradas en servidor y responder con códigos HTTP adecuados.
- Definir formato uniforme de errores con código, mensaje y detalles de validación.
- Documentar esquemas y operaciones mediante OpenAPI.
- Paginar listados que puedan crecer y permitir filtros por fechas/estado cuando se definan.
- Usar `BigDecimal` para importes monetarios; no usar coma flotante binaria para dinero.
- Evitar que el cliente decida el total final de una venta: el servidor calcula precios y total.
- Decidir una estrategia de idempotencia para evitar ventas duplicadas ante reintentos de red.

## 7. Persistencia y operación

- PostgreSQL es el candidato natural por la dependencia existente, sujeto a confirmar entorno y operación.
- Usar migraciones versionadas (por ejemplo, Flyway o Liquibase; elección pendiente) en lugar de depender de creación automática del esquema en producción.
- Mantener credenciales y secretos fuera del repositorio mediante variables o gestor de secretos.
- Definir copias de seguridad, retención y procedimiento de restauración.
- Configurar zona horaria y moneda explícitamente.
- Preparar perfiles separados para desarrollo, pruebas y producción.
- Acordar política de imágenes: proveedor/almacenamiento, tamaño máximo, formatos y eliminación.

## 8. Fases sugeridas

1. **Descubrimiento:** responder preguntas, identificar reglas y priorizar MVP.
2. **Estructura del monorepo:** acordar nombres y mover/configurar Spring Boot bajo `backend/`; documentar ejecución local.
3. **Fundamentos:** configuración, persistencia, migraciones, validación, manejo de errores y OpenAPI.
4. **Catálogo:** CRUD de platos y disponibilidad.
5. **Inventario:** artículos, movimientos, consultas y reglas de saldo.
6. **Ventas:** detalles históricos, métodos de pago manuales y consultas.
7. **Recetas y devoluciones:** consumo automático por receta versionada y registro de devoluciones con sus efectos definidos sobre inventario y caja.
8. **Finanzas y caja:** gastos, fondo inicial, movimientos, conteo de efectivo al cierre, diferencias e informes básicos.
9. **Acceso y operación:** autenticación, roles y permisos administrables, auditoría JPA, respaldos y configuración de producción.
10. **Contrato frontend-backend:** publicar OpenAPI y acordar CORS, sesión/tokens y manejo de errores antes de implementar el frontend.

## 9. Preguntas para determinar el alcance

### A. Negocio y operación

1. ¿Cómo se llama el restaurante y el sistema será para una sola sucursal?
   **Respuesta:** El restaurante se llama Yaps
2. ¿Hay otras sucursales previstas en el corto plazo?
   **Respuesta:** No pero el sistema debe de ser capaz de manejar varias sucursales.

3. ¿Quiénes usarán el sistema y cuántas personas aproximadamente?
   **Respuesta:** Inicialmente lo usarán el administrador (dueño) y la cajera. Los roles y permisos por módulo serán administrables para que posteriormente se puedan crear roles como cocina o despacho con acceso limitado.

4. ¿Qué tareas realiza hoy la cajera desde que inicia hasta que termina su turno?
   **Respuesta:** Abre caja, inicia con las transacciones, registra los pagos, gastos y registra los platos de comida que el personal consume, asi no hace desvariar la caja, y termina con el cierre de caja.

   Una tarea adicional es saber en que platillos se van los insumos, anoche estaba hablando con la cajera del lugar y me dijo que no sabe en que cosas se le van los insumos por ejemplo esta semana le traen 5 paquetes de salchichas y ella queire saber en que platillos se le fueron la salchicha y en que tiempo en 1 dia, 2 dias o en solo una semana.... los platillos relacionados a la salchicha seria la salchipapa, salchi arroz, salchipollo, etc. tienes alguna duda??

5. ¿Qué problema es prioritario resolver primero: menú, stock, ventas, caja o gastos?
   **Respuesta:** Stok el inventario de cada insumo es prioritario es lo que ahce desvariar, el problema visto que es ahora hay un inventario respaldado por el cajero, si el cajero falta 4 dias el inventario pierde seguimiento y tras la ventas el uso y demas no se sabe que es lo que paso con el inventario, si falta si sobra si la caja cuadro o no..... entonces ahi en ese laso de tiempo donde el cajero esta ausente no se sabe que es lo que paso cuanto se vendio esos dias donde no estaba el cajero y que cosas se termino uusando por asi decirlo ya no hay aceite pero el cajero no sabia por que estaba fuera del trabajo y pues ahi ya esta el problema

6. ¿Qué operaciones deben poder realizarse desde el primer día del MVP?
   **Respuesta:** El manejo de inventario y caja, incluyendo apertura y cierre. Al abrir, el dueño deja un fondo inicial de efectivo para dar cambio.

7. ¿Qué dispositivos usarán: computadora, tablet o teléfono?
   **Respuesta:** Lo usara una computadora pero tambien seria bueno implementarlo para un telefono y tablet hacerlo responsivo

8. ¿El sistema debe funcionar si se cae temporalmente internet o la red local?
   **Respuesta:** No si el internet se cae el sistema no deberia de funcionar al ser un sistema web y no un sistema de escritorio

9. ¿Qué volumen aproximado de ventas y productos manejan por día?
   **Respuesta:** se tiene un volumen estimado para unas 300 transacciones diarias

10. ¿Hay horarios, turnos o días de operación que deban reflejarse en reportes?
   **Respuesta:** Si, la cajera atiende 6 dias a la semana y descansa uno, el reporte debe de cosiderar el nombre de usuario, y el horario de atencion, la caja se cierra al final de la jornada pero esto lo debe de cerrar la cajera cuando sea el final de jornada



### B. Menú y productos

11. ¿Qué campos debe tener cada plato además de nombre, descripción y precio?
   **Respuesta:** Por ahora con esos campos esta chevere

12. ¿Se necesita subir una foto por plato? ¿Se guardará en el servidor o en un servicio de archivos?
   **Respuesta:** Si se neceita subir una foto del plato y si se guardara en el mismo servidor

13. ¿Los platos se agruparán en categorías (hamburguesas, bebidas, acompañamientos, etc.)?
   **Respuesta:** Si, los platos se agruparan por categorias pero tambien cada plato tendra su variacion por ejemplo:
   Plato salchipollo
   Una presa de pollo y una porcion de rica salchicha, acompañado de papas fritas .............................. 25bs
   Solo con papas o a la canasta...............29bs
   mixto.......................................29bs

   Estas creo que son variaciones del mismo platillo no es asi?? pero de esa manera esta en su menu los grupos, y por su puesto las bebidas

14. ¿Se necesitan tamaños, variantes o modificadores (extra queso, sin cebolla, tamaño grande)?
   **Respuesta:** Si, ya te mencione las variaciones de los platillos y acad variacion tiene su propio precio
   Plato salchipollo
   Una presa de pollo y una porcion de rica salchicha, acompañado de papas fritas .............................. 25bs
   Solo con papas o a la canasta...............29bs
   mixto.......................................29bs

15. ¿Se venden combos con precio propio y componentes de inventario?
   **Respuesta:** Sí, se venden combos como el combo "Yap's". Son bolivianismos de El Alto.
   Este combo tiene lo siguiente:
   Una presa de pollo, acompañado de papas fritas y postrecito, Puedes elejir entre arroz, fideo o mixto..................(Sin precio por ahora)
   y tiene una variante este combo
   Solo con papas o a la canasta..................(Sin precio por ahora)

   Esta es una variacion del combo

   Hay combos como esos, estos combos varian por el ejemplo el combo "Sip's" Este combo contiene
   Dos presas de pollo surtidas acompañado de papas fritas y postrecito Puedes elejir entre arroz o fideo..................(Sin precio por ahora)
   Solo con papas o a la canasta..................(Sin precio por ahora)
   Mixto arroz y fideo..................(Sin precio por ahora)

16. ¿Un plato puede tener más de un precio (salón, para llevar, delivery)?
   **Respuesta:** Si contamplalo pero por ahora no tiene un precio diferente sin embargo seria bueno contemplarlo cuando el negocio crezca

17. ¿Se requiere habilitar/deshabilitar temporalmente un plato agotado?
   **Respuesta:** Si Se debe poder habilitar o deshabilitar un plato segun la cajera lo decida

18. ¿Al retirar un plato del menú se debe archivar conservando el historial?
   **Respuesta:** Si, se debe conservar como un plato historico

19. ¿Quién puede cambiar precios y se debe guardar quién/cuándo lo hizo?
   **Respuesta:** Puede cambiar precios la cajera y el dueño y si se contampla quien lo cambio por la auditoria ya configurada en el proyecto

20. ¿Se requiere importar el menú actual desde una hoja de cálculo?
   **Respuesta:** Si, añade la opcion de importar desde un eel pero lo mas probable es que sea creado en el mismo sistema


### C. Inventario

21. ¿Qué cosas se controlarán: ingredientes, bebidas envasadas, empaques, productos terminados u otros?
   **Respuesta:** En el invetario debe de contemplarse los refrescos, por caja y paquete, pollos enteros tambien por unidad Salchicha por paquete, milanesa por kilo, hamburquesas por kilo, lomos por kilo, de los lomos se debe de colocar cuantos salieron de un kilo lo mismo con las milanesas por lo tatno es un inventario bastante extenso y variado, no es asi?? seria bueno seleccionar el producto, en que se maneja, paquete, caja, kilo u otra presentacion, si no hay que se pueda crear y a partir de alli se use el inventario

22. ¿Se manejarán insumos por unidad, peso, volumen o varias unidades para un mismo artículo?
   **Respuesta:** Se manejan insumos por kilo, caja, unidad, paquete y otras presentaciones. Para algunos productos vendidos por porción, como lomito o milanesa, debe poder definirse cuánto producto utilizable se obtiene de una cantidad comprada (por ejemplo, cuántas porciones salen de un kilo). Las reglas específicas se definirán en las preguntas adicionales al final del documento.

23. ¿Qué unidades de medida necesitan (unidad, botella, caja, gramo, kilogramo, mililitro, litro)?
   **Respuesta:** Necesito unidad, botella, caja, gramo, kilogramo, mililitro, litro y que se pueda gestionar las unidades de medida, tal vez mas adelante manejen por quintal o por arroba...

24. ¿Hace falta convertir automáticamente, por ejemplo cajas a botellas o kilogramos a gramos?
   **Respuesta:** Sí. Las conversiones serán configurables por artículo o presentación; por ejemplo, una caja de Coca-Cola puede contener 6 unidades y una caja de pollos 10. No se asumirá una equivalencia universal para todas las cajas.

25. ¿El saldo inicial de inventario se cargará manualmente al comenzar a usar el sistema?
   **Respuesta:** Sí. Al poner en marcha el sistema, la cajera o el administrador cargarán las existencias iniciales de los artículos. Después, el saldo cambiará mediante entradas, ventas, consumos, devoluciones, mermas y ajustes registrados; no se volverá a cargar como saldo inicial cada día.

26. ¿Qué significa el ejemplo de seis botellas: saldo fijo que se conserva o saldo que cambia cuando se venden?
   **Respuesta:** El saldo cambia con cada movimiento. Por ejemplo, si se registran seis botellas y se venden dos, el saldo queda en cuatro.

27. ¿Cada entrada debe registrar proveedor, costo, factura o fecha de vencimiento?
   **Respuesta:** Cada entrada al inventario debe de registrar costo, proveedor y fecha de vencimiento opcional, ya que a veces se maneja verdura o condimentos agranel que no tienen fecha de vencimiento

28. ¿Se necesitan lotes, vencimientos o alertas de productos próximos a vencer?
   **Respuesta:** Si se nesecita alertas de productos proximos a vences con stok dentro del inventario en caso de que no se haya configurado fecha de vencimiento una alerta por cantidad minima, la cantidad minima debe de ser administrable es decir el dueño o la cajera debend e poder programar una alerta segun la cantidad que ellos consideren que necesita una alerta dentro del stock

29. ¿Se manejarán desperdicios, consumo interno, cortesías y devoluciones como motivos separados?
   **Respuesta:** Si se manejaran Consumo interno, cortesia a los dueños o aquien corresponda y tambien deboluciones en casos necesarios, con un motivo o descripcion del por que

30. ¿Quién podrá registrar ajustes de inventario y se exigirá un motivo?
   **Respuesta:** La cajera y el dueño podra registrar ajustes de invenatario y si, deben de colocar un motivo para hacer el ajuste

31. ¿Se debe impedir que una salida deje el saldo negativo?
   **Respuesta:** Si, se debe de alertar sobre el saldo y si una salida de caja deja con numeros negativos se debe de mostrar una alerta

32. ¿Qué nivel mínimo debe disparar una alerta de reposición y cómo se notificará?
   **Respuesta:** Un modal de color rojo o naranja mostrando un mensaje de alerta, especificando que hay minimos

33. ¿Se necesita historial de inventario valorizado y costo promedio por artículo?
   **Respuesta:** Sí. Se requiere historial de inventario valorizado y costo promedio por artículo para informes y análisis. El método exacto de cálculo del costo promedio deberá definirse al diseñar compras y movimientos.

34. ¿Se controlarán inventarios por sucursal o ubicación física?
   **Respuesta:** Si seria de contemplarlo por sucursal, por ahora solo hay una sucursal pero el negocio quiere una 2da sucursal asi que si se debe de contemplar para una sucursal diferente

35. ¿Se requiere conteo físico/cierre de inventario y comparación con el saldo del sistema?
   **Respuesta:** Si se debe de hacer un cruce de informacion con un conteo fisico contra lo que se refleja en el sistema

### D. Recetas y ventas

36. ¿Cada plato debe tener receta para descontar ingredientes automáticamente?
   **Respuesta:** Sí. Los platos, variantes y combos que consuman insumos tendrán recetas administrables. Al completar una venta, el sistema descontará del inventario las cantidades configuradas en la receta.

37. ¿Quién definirá cantidades por receta y con qué unidades se expresarán?
   **Respuesta:** Las definiran la cajera y el dueño, usaran la medida por plato, canasta y otros, que sea administrable

38. ¿Las recetas tendrán versiones para preservar la fórmula usada en ventas anteriores?
   **Respuesta:** Sí. Las recetas tendrán versiones y cada venta conservará la versión aplicada al momento de su registro para poder identificar qué cantidades se descontaron.

39. ¿Qué debe ocurrir si falta stock: bloquear venta, permitirla con advertencia o descontar hasta cero?
   **Respuesta:** Si falta stock debe de bloquear la venta, y mandar un aviso indicando que falta stock

40. ¿La venta se registra al confirmar el pedido o al completar el pago/entrega?
   **Respuesta:** Al confirmar el pago / entrega

41. ¿Se registrarán ventas por plato, por combo y por modificadores?
   **Respuesta:** Se registran ventas por plato y combo, y también por artículos individuales como presas, papas, postres y porciones de arroz.

42. ¿Se necesita identificar cada venta con número de orden o número de ticket?
   **Respuesta:** Numero de orden

43. ¿Qué métodos de pago se registrarán (efectivo, transferencia, tarjeta externa, QR u otros)?
   **Respuesta:** Efectivo y QR

44. ¿Se requiere dividir una venta entre varios métodos de pago?
   **Respuesta:** Sí. Aunque normalmente se pagará por completo con efectivo o QR, una venta podrá dividirse entre ambos métodos. La suma registrada por método debe cubrir el total de la venta.

45. ¿Se registrará el importe recibido y el cambio calculado para pagos en efectivo?
   **Respuesta:** El sistema mostrará cuánto debe pagar el cliente según el pedido y registrará que el pago se completó. No se guardarán el efectivo entregado ni el cambio. Si una venta se paga parcialmente con QR y parcialmente en efectivo, sí se registrarán los importes asignados a cada método.

46. ¿Se emitirán recibos o facturas? ¿Qué requisitos legales y fiscales aplican en el país?
   **Respuesta:** Si se emitiran factura, pero eso dejemoslo para mas adelante

47. ¿Se permitirán anulaciones de venta?
   **Respuesta:** No. En este alcance no existirá una operación de anulación; se gestionarán devoluciones, que son operaciones distintas.

48. ¿Quién puede registrar una devolución y qué datos requiere?
   **Respuesta:** La administradora y la cajera podrán procesar devoluciones sin autorización previa. La devolución deberá quedar registrada como una operación propia, vinculada a la venta cuando corresponda, con descripción obligatoria y reembolso completo en efectivo. Las devoluciones parciales aplican solo a ciertos productos, a criterio de la cajera. Una devolución no reingresa alimentos preparados al inventario.

49. ¿Cómo se tratarán descuentos, promociones, propinas, impuestos y cargos de delivery?
   **Respuesta:** Por ahora no se incluirán descuentos, promociones, propinas, impuestos ni cargos de delivery. La pasarela de pago tampoco forma parte del alcance actual.

50. ¿Se necesita buscar ventas por fecha, cajero, número de orden, producto o método de pago?
   **Respuesta:** Si, se necesita buscar ventas por fecha, cajero, número de orden, producto o método de pago


### E. Caja y finanzas

51. ¿Se necesita apertura y cierre de caja por turno?
   **Respuesta:** Si, se necesita apertura y cierre de caja por turno

52. ¿El sistema debe calcular el efectivo esperado y registrar el efectivo contado?
   **Respuesta:** Sí. Al cerrar la caja, el sistema calculará el efectivo esperado considerando el fondo inicial, la porción en efectivo de las ventas y los ingresos y egresos de efectivo registrados. La cajera ingresará el efectivo contado; el sistema mostrará la diferencia. Se permitirá cerrar aunque exista una diferencia, pero será obligatorio registrar el motivo. El cierre quedará identificado con el nombre de quien lo realizó y se mostrará al administrador con su diferencia.

53. ¿Se anotarán retiros, ingresos manuales, fondos iniciales o depósitos durante el turno?
   **Respuesta:** Sí. Cada turno permitirá registrar el fondo inicial de efectivo destinado a dar cambio, ingresos manuales, retiros y depósitos de efectivo. Cada movimiento guardará monto, fecha, hora, tipo, motivo y usuario responsable, y participará en el cálculo del saldo esperado al cierre. Los pagos QR cuentan como ingresos de venta, pero no como efectivo disponible en caja; los gastos y demás egresos de la sucursal se pagan en efectivo.

54. ¿Qué tipos/categorías de gastos necesita registrar el negocio?
   **Respuesta:** El sistema deberá permitir registrar y clasificar los gastos del negocio en categorías como servicios básicos, alquiler, personal, transporte, mantenimiento, insumos, publicidad, impuestos y otros gastos operativos. Además, deberá permitir crear, modificar y administrar categorías personalizadas según las necesidades del negocio.

Cada gasto deberá registrar su monto, fecha, categoría, descripción y usuario responsable, facilitando la generación de reportes y el control financiero. En el alcance actual, los gastos de la sucursal se pagan en efectivo y afectan el efectivo esperado de la caja correspondiente.

55. ¿Los gastos requieren comprobante o imagen adjunta?
   **Respuesta:** El sistema deberá permitir adjuntar comprobantes o imágenes como respaldo de los gastos registrados, aceptando archivos en formatos JPG, PNG y PDF.

Los comprobantes serán opcionales por defecto, pero el administrador podrá configurar su obligatoriedad según la categoría del gasto.

Cada archivo adjunto deberá quedar asociado al registro correspondiente para facilitar su consulta, verificación y auditoría posterior.

56. ¿Qué moneda se usará y se aceptan pagos en más de una moneda?
   **Respuesta:** Solo se usara Bolivianos, y no se aceptara pagos en otra moneda

57. ¿Qué informes son imprescindibles (resumen diario, por turno, por producto, gastos, utilidad estimada)?
   **Respuesta:** El sistema deberá generar informes de ventas diarias, semanales y mensuales; ventas por turno y cajero; ventas por producto y categoría; gastos operativos; movimientos y cierres de caja; inventario; métodos de pago y utilidad estimada.
Los informes deberán permitir filtrar la información por rangos de fechas, productos, categorías y usuarios, según corresponda.

Además, deberán visualizarse mediante tablas y gráficos estadísticos, con opciones de exportación a PDF y Excel, para facilitar el análisis y la toma de decisiones del propietario o administrador.

**NOTA:** Los reportes deberán generarse con JasperReports; la dependencia ya está en Maven.

58. ¿Los informes deben poder descargarse en CSV, Excel o PDF?
   **Respuesta:** Exel y PDF

59. ¿Cómo se deben considerar las devoluciones en los totales?
   **Respuesta:** Las devoluciones se registrarán como operaciones propias vinculadas a la venta cuando corresponda, no como anulaciones. El tratamiento de importes, caja e inventario se definirá con las preguntas adicionales.

60. ¿Se necesita conocer utilidad estimada usando costo de recetas/insumos o solo ventas menos gastos registrados?
   **Respuesta:** Las recetas e insumos sí se gestionarán para controlar y descontar inventario automáticamente. Sin embargo, no se usarán para calcular el costo de producción ni la utilidad por plato en esta etapa. El resultado financiero estimado será ingresos por ventas menos gastos registrados en el período, considerando las devoluciones según la regla que se defina. El indicador será informativo y no necesariamente representará la utilidad neta real del negocio.


### F. Usuarios, seguridad y auditoría

61. ¿Qué roles existirán (administrador, cajero, cocina, encargado de inventario, contador)?
   **Respuesta:** El sistema contará con dos roles principales:

**1. Administrador:** Corresponderá al propietario del negocio, quien tendrá acceso completo a todos los módulos y funcionalidades del sistema, incluyendo gestión de usuarios, roles y permisos, ventas, caja, inventario, gastos, reportes financieros y configuraciones generales.

**2. Cajera:** Será responsable de registrar ventas, realizar operaciones de caja y gestionar el inventario, incluyendo el registro de productos, actualización de existencias y consulta de movimientos, conforme a los permisos establecidos.

El contador del negocio trabaja de manera externa y no requiere acceso directo al sistema, por lo que no se implementará un rol específico para contabilidad.

El sistema deberá controlar el acceso a las funcionalidades mediante permisos asociados a cada rol, restringiendo las operaciones administrativas y la consulta de información financiera sensible.

62. ¿Qué operaciones puede realizar cada rol?
   **Respuesta:** **Administrador (propietario del negocio):**

Tendrá acceso completo a todas las funcionalidades del sistema, incluyendo la administración de usuarios, ventas, productos, inventario, gastos, caja, reportes financieros, configuraciones y gestión de sucursales.

**Cajera (encargada de inventario):**

Podrá realizar las siguientes operaciones dentro de la sucursal asignada:

- Registrar ventas y comprobantes internos; la emisión de facturas queda para una etapa posterior.
- Realizar aperturas y cierres de caja.
- Registrar movimientos de efectivo.
- Registrar, consultar y modificar productos.
- Actualizar las existencias del inventario.
- Modificar los precios de venta de los productos.
- Registrar y consultar gastos correspondientes a su sucursal.
- Procesar devoluciones sin autorización previa.
- Consultar los reportes de ventas y movimientos correspondientes a sus turnos.

La cajera no tendrá acceso a la administración de usuarios, configuración general del sistema ni reportes financieros globales.

Los permisos de cada rol serán configurables por módulo. Inicialmente solo se crearán Administrador y Cajera; los roles futuros podrán recibir acceso únicamente a los módulos autorizados.

**Control y auditoría:** Se usará la auditoría JPA existente, que registra quién creó o modificó cada entidad y la fecha correspondiente. No se implementará un historial de versiones de los precios del menú. La venta conservará el precio que se aplicó al registrarla.


63. ¿Cada trabajador tendrá una cuenta individual o habrá una cuenta compartida por caja?
   **Respuesta:** Cada trabajador tendrá una cuenta individual.

64. ¿Cómo iniciarán sesión: correo/contraseña, usuario/PIN u otro método?
   **Respuesta:** Usuario y contraseña un login como cualquier otro

65. ¿Se necesita recuperar contraseña o desactivar usuarios desde administración?
   **Respuesta:** Si, se debe poder recuperar el usuario y desactivar usuarios desde administración

66. ¿Qué acciones deben quedar auditadas y cuánto tiempo se conserva el historial?
   **Respuesta:** Se utilizará la auditoría JPA ya configurada para registrar quién creó o modificó cada entidad y cuándo. No se requiere guardar una bitácora con el valor anterior y nuevo de cada campo; tampoco se mantendrá un historial de precios del menú en esta etapa.

67. ¿Se necesita cerrar sesión automáticamente tras inactividad?
   **Respuesta:** Si, se debe cerrar sesión automáticamente tras inactividad.


### G. Tecnología y operación

68. ¿Dónde se ejecutará el sistema: computadora local, servidor del restaurante o nube?
   **Respuesta:** Sera en un servidor linux

69. ¿Ya existe un proveedor/servidor para PostgreSQL o se necesita definirlo?
   **Respuesta:** No aun no hay proveedor, lo mas seguro es que la bd este dentro del propio servidor que alojara el proyecto

70. ¿Qué presupuesto y experiencia hay para operar base de datos, almacenamiento de imágenes y respaldos?
   **Respuesta:** Aun no tengo la cantidad definida pero se espera que sea un presupuesto medio.

71. ¿Cada cuánto se respaldarán los datos y quién probará su restauración?
   **Respuesta:** Cada 24 horas y un administrador del servidor, nada mas.

72. ¿Qué zona horaria y formato de fecha deben mostrarse en reportes?
   **Respuesta:** La zona horaria sera la del servidor y el formato de fecha sera DD-MM-YYYY

73. ¿Qué disponibilidad se espera y cuánto tiempo de interrupción es aceptable?
   **Respuesta:** La disponibilidad objetivo y los tiempos de recuperación no se definirán en esta etapa. Se revisarán más adelante, al elegir la infraestructura y el presupuesto de operación.

74. ¿Se necesitará integrar impresora de tickets, lector de códigos o cajón de dinero?
   **Respuesta:** No por ahora

    75. ¿Qué tecnología se prefiere para el frontend y cómo se desplegará junto al backend?
       **Respuesta:** La tecnologia requerida sera Vue con Vite y TS, junto a turbo..... la plantilla ya esta en el frontend si queires puedes revisarla, es una plantilla de otro proyecto asi que hay que adaptarla

76. ¿El frontend y backend tendrán dominios distintos? Esto determina CORS y parte de la estrategia de sesión.
   **Respuesta:** No, tanto el backend como el frontend tendrán el mismo dominio.

77. ¿Hay una fecha objetivo o un presupuesto máximo para el MVP?
   **Respuesta:** La primera propuesta seria el 5 de noviembre

78. ¿Quién será responsable de validar las reglas y aceptar cada fase?
   **Respuesta:** Yo merido jajajajaja


## 10. Criterios de aceptación iniciales propuestos

- Un plato puede crearse con nombre, descripción y precio, y luego consultarse y editarse mediante la API.
- Un artículo puede recibir una entrada de seis botellas y tanto el saldo como el movimiento siguen disponibles después de reiniciar el backend.
- Cada ajuste de inventario deja fecha, cantidad y motivo consultables.
- Una venta conserva el precio unitario y el total aplicados en ese momento.
- El registro de venta no requiere pasarela de pago.
- El frontend podrá descubrir operaciones y formatos mediante documentación OpenAPI.
- Una venta descuenta las cantidades definidas por la receta vigente y se bloquea con un aviso si algún insumo queda insuficiente.
- El cierre de caja compara el efectivo esperado con el efectivo contado; si existe diferencia, permite cerrar con motivo y muestra quién realizó el cierre.
- Los pagos de una venta pueden dividirse entre efectivo y QR y deben cubrir el total.
- Las devoluciones se registran como operaciones distintas de las ventas; en esta etapa no existe anulación de ventas.

## 11. Decisiones detalladas: menú, recetas, inventario, pagos y devoluciones

Estas preguntas y respuestas detallan cómo se conectan los artículos vendibles con los insumos y forman parte de las reglas acordadas para definir el modelo de datos y los descuentos automáticos.

### A. Estructura del menú

1. ¿Cada variante (por ejemplo, “mixto” o “solo con papas”) debe ser un producto independiente con su propio precio y receta, o una opción dentro del plato principal?

**R:** Una opcion dentro del plato principal, casi no cambia la receta Solo son variaciones minimas

2. ¿Una variante puede cambiar tanto el precio como los ingredientes o cantidades de la receta?

**R:** Si una variante puede cambiar tanto el precio como los ingredientes o cantidades de la receta, pero el cambio no es tan grande y se asemeja mucho a la receta original.

3. ¿Los combos tendrán un precio propio independiente de la suma de los productos que contienen?

**R:** Si los combos tendrán un precio propio independiente de la suma de los productos que contienen

4. Si un combo permite elegir arroz, fideo o mixto, ¿esa elección será obligatoria y cambiará la receta del combo?

**R:** Si sera obligatoria y cambiará la receta del combo jejejeje

5. ¿Los componentes de un combo se mostrarán como líneas separadas en la orden o como una sola línea con opciones seleccionadas?

**R:** Como una sola línea con opciones seleccionadas

6. ¿Papas, arroz, postres, presas y bebidas se venderán como productos independientes además de poder formar parte de platos y combos?

**R:** Si se venderan como porciones independientes, pero ay que hacerlo administrativo por que no creo que solo estos productos se vendan como porciones

7. ¿Se permitirán extras o sustituciones (por ejemplo, agregar una presa o cambiar guarnición)? ¿Cada uno tendrá precio y consumo de inventario propios?

**R:** Si se permitiran extras y sustituciones, pero no se permitiran cambios en la receta

8. ¿Los precios por salón, para llevar y delivery se configurarán desde el MVP o se dejarán para una fase posterior?

**R:** Se ocnfiguraran desde el salon


### B. Recetas, unidades y rendimiento

9. ¿Cada artículo vendible debe tener una receta obligatoria antes de habilitarlo para la venta, o puede venderse sin receta?

**R:** Debe de tener una receta obligatoria asi se calcula en el inventario las cantidades, pero las porciones se pueden vender sin receta y los extras tambien pero hay que hacer que el stock lo considere para que disminuya el inventario

10. ¿Qué unidad se usará como saldo base para cada tipo de insumo (por ejemplo, gramos para carnes, mililitros para líquidos y unidades para bebidas)?

**R:** Se usara la unidad de medida que figura en el inventario

11. Para carnes compradas por kilo, ¿se controlará el consumo por peso (gramos) o por porciones obtenidas del kilo?

**R:** Se controlara por porciones obtenidas del kilo

12. Cuando se registra un rendimiento como “10 porciones por kilo”, ¿se debe descontar una décima parte de kilo por porción vendida, y cómo se manejarán sobrantes o mermas?

**R:** Se debe descontar una décima parte de kilo por porción vendida, y los sobrantes o mermas se manejarán como parte del inventario

13. ¿Las recetas medirán cantidades exactas (gramos/ml/unidades) o admitirán medidas operativas como “una canasta” que luego se conviertan a una cantidad base?

**R:** Se admitiran medidas operativas como “una canasta” que luego se conviertan a una cantidad base

14. ¿La cajera podrá cambiar la receta activa cuando cambien las porciones, y desde qué momento se aplicará a nuevas ventas?

**R:** La cajera podrá aplicar una modificación temporal de receta a una venta específica. Esta modificación no cambiará la receta original ni afectará las ventas posteriores; las demás ventas seguirán usando la receta configurada vigente.

15. Si una venta se devuelve después de preparar el producto, ¿se repondrá el inventario automáticamente o la devolución será solo financiera? ¿Se decidirá caso por caso?

**R:** La devolución será solo financiera. Los alimentos preparados no se devuelven al inventario.

16. En devoluciones parciales, ¿se devolverán al inventario solo los componentes no preparados o se registrará el retorno íntegro del producto?

**R:** No se devuelve ningún insumo al inventario por una devolución, porque los alimentos preparados no pueden reutilizarse por razones de higiene. Las devoluciones parciales se permiten solo para ciertos productos, a criterio de la cajera, y se reembolsan en efectivo.


### C. Compras, mermas y conteo

17. ¿Cada compra/entrada será un lote separado con costo y vencimiento, o basta con actualizar el saldo total del artículo?

**R:** Cada compra sera un lote separado con costo y vencimiento solo si aplica el vencimiento al producto

18. ¿Debe el sistema elegir qué lote consumir primero (por vencimiento) y avisar antes de que caduque?

**R:** Si el sistema debe elegir qué lote consumir primero (por vencimiento) y avisar antes de que caduque, se debe tener en cuenta que en un restaurante es importante mantener la calidad de los productos, por lo que se debe priorizar el consumo de los lotes más cercanos a su fecha de vencimiento.

19. ¿Qué motivos de salida se necesitan además de venta, consumo del personal, cortesía, merma y devolución?

**R:** Además de los motivos mencionados, se pueden considerar motivos como pérdida, robo, desechos, etc.

20. Al hacer conteo físico, ¿el sistema debe crear automáticamente un ajuste por la diferencia después de que la cajera o el administrador lo confirme?

**R:** Si el sistema debe crear automáticamente un ajuste por la diferencia después de que la cajera o el administrador lo confirme, se debe tener en cuenta que esto puede ayudar a mantener la precisión de los inventarios y evitar errores humanos.

21. ¿Se requiere costo promedio o valorización de inventario para reportes? La respuesta actual a la pregunta 33 está vacía.

**R:** Si se requiere costo promedio o valorización de inventario para reportes, se debe tener en cuenta que esto puede ayudar a tener una mejor visión de los costos y el valor de los inventarios, lo que puede ser útil para toma de decisiones y análisis financieros..

### D. Pagos, devoluciones y caja

22. Para pagos mixtos, ¿la cajera ingresará cuánto se pagó por QR y el sistema calculará el resto como efectivo?

**R:** En estas situaciones el sistema no calculará el resto como efectivo, sino que se deberá ingresar manualmente el tipo de pago restante ya sea efectivo o QR.

23. Si se devuelve una venta pagada con QR y efectivo, ¿cómo se registrará el importe devuelto y cómo se repartirá entre los métodos de pago originales?

   **R:** Toda devolución, incluso de una venta pagada total o parcialmente por QR, se reembolsa íntegramente en efectivo.

24. ¿Una devolución podrá ser parcial (solo algunos productos o cantidades) o siempre incluirá toda la venta?

**R:** Puede ser completa o parcial. La devolución parcial solo aplica a ciertos productos y queda a criterio de la cajera. Tanto la devolución completa como la parcial se reembolsa íntegramente en efectivo. La descripción del motivo es obligatoria.

25. ¿Qué motivos de devolución se ofrecerán y cuáles requerirán descripción obligatoria?

**R:** Los motrivos lo dejamos libre puede ser por cualquier motivo, la descripcion si se pedira en el momento de la devolucion

26. ¿Una devolución de comida ya preparada vuelve a ingresar algún insumo al inventario, o solo se registra como salida financiera/ajuste con motivo?

**R:** No vuelve a ingresar ningún insumo al inventario. Se registra la devolución como una operación financiera vinculada a la venta cuando corresponda, con la descripción del motivo.

27. ¿Las devoluciones se descuentan de los ingresos del día en que se procesan o del día de la venta original?

**R:** las devoluciones se procesan de los ingresos del dia en que se procesan, generalmente no hay devoluciones de la semana pasada, las devoluciones o reclamos se hacen al momento

28. ¿Los gastos pagados en efectivo se descuentan automáticamente del saldo de caja del turno? ¿Y los pagados por QR?

**R:** Los gastos se registran en la fecha en que ocurren y todos los gastos de la sucursal se pagan en efectivo. Los pagos QR solo representan ingresos de ventas y no se usan para pagar gastos ni otros egresos. Por tanto, los gastos reducen el efectivo esperado de la caja correspondiente.


### E. Precios, orden y cierre

29. ¿El precio de cada línea se fija al crear el pedido o se consulta al confirmar el pago? ¿Debe conservarse aunque el precio del menú cambie antes del pago?

**R:** El precio no se fija al crear el pedido. Al confirmar el pago, el sistema consulta el precio vigente del menú, actualiza el total y muestra el importe actualizado para que la cajera lo confirme con el cliente antes de completar el cobro. La venta conserva como fotografía histórica los precios usados al confirmarla.

30. ¿El sistema asignará números de orden consecutivos por sucursal y jornada, o habrá otra convención?

**R:** El sistema asignará números de orden consecutivos por sucursal y jornada

31. ¿Se permitirá más de una caja/turno abierto simultáneamente en la misma sucursal?

**R:** Si se llegara a permitir más de una sesion de caja abierta simultaneamente en una sucursal, igual realizara la apertura de caja

32. Si el efectivo contado no coincide con el esperado, ¿se permitirá cerrar la caja dejando registrada la diferencia y un motivo?

**R:** Se permitirá cerrar la caja aunque el efectivo contado no coincida con el esperado. La cajera deberá registrar un motivo obligatorio para la diferencia. El cierre mostrará claramente el monto esperado, el monto contado, la diferencia y el nombre de la persona que lo cerró; el administrador podrá consultar e identificar los cierres con diferencia.



## 12. Próximo paso

Las respuestas de la sección 11 ya definen las reglas principales de menú, recetas, inventario, pagos, devoluciones y caja. El siguiente paso es revisar las decisiones que aún requieren precisión (por ejemplo, cálculo del costo promedio y reglas detalladas de sucursales), cerrar el modelo de datos y el contrato inicial de endpoints. Después se puede mover el proyecto a `backend/` y adaptar la plantilla Vue con Vite y TypeScript existente en `frontend/`. La disponibilidad y los tiempos de recuperación quedan para una etapa posterior.

## Nota técnica

Para las entidades, usar IDs de tipo `Long` con la convención `idPersona`, que JPA convertirá a `id_persona` mediante snake case. Usar Lombok para getters, setters y demás código repetitivo.
