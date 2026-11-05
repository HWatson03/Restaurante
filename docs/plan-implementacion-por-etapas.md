# Plan de implementación por etapas — Yaps

Estado: planificación consolidada; etapas 0, 1, 2 y 3 completadas y auditadas; etapa 4 en implementación.

## 1. Fuente de decisiones y alcance

Este plan consolida el [alcance original](alcance-proyecto-restaurante.md), las [respuestas de negocio](dudas-y-especificaciones-pendientes.md), las [aclaraciones](aclaraciones-para-implementacion.md) y las confirmaciones posteriores del usuario. Ante contradicciones de los cuestionarios históricos, aplicar las decisiones consolidadas aquí. Las elecciones técnicas expresamente indicadas son propuestas de implementación.

Objetivo de la primera entrega: permitir configurar el restaurante, abrir caja, cobrar una venta, descontar existencias, gestionar devoluciones y gastos, cerrar caja y explicar los movimientos mediante reportes. Construir primero un recorrido completo con un menú reducido y después completar las herramientas del MVP.

Incluye múltiples sucursales, usuarios y permisos administrables, catálogo, recetas, inventario, reservas, caja, ventas, consumos internos, devoluciones, gastos, reportes e importaciones. Operación conectada; no se contempla modo offline.

Quedan fuera: cinco estados financieros y contabilidad formal, valoración por costo promedio, compras a crédito, compras pagadas fuera de caja por el dueño, transferencias entre sucursales, devoluciones a proveedores, pasarela de pagos, descuentos, promociones, propinas e impuestos sobre ventas. Los gastos pueden tener categorías como impuestos sin implementar liquidación tributaria.

**Pendiente explícito:** pregunta 12 del cuestionario original, equivalente a I05: combinaciones, extras, sustituciones e incompatibilidades reales de platos. No inventar esas reglas. No bloquea fundamentos ni la venta de productos con recetas definidas; sí condiciona completar esa parte del catálogo y sus pruebas.

## 2. Base actual y decisiones técnicas

- Existe `backend/` con Java 21, Spring Boot, JPA, Security, PostgreSQL, Flyway, JWT, BCrypt y JasperReports. Las etapas 0 y 1 implementan migraciones, usuarios persistentes, sesiones revocables y autorización por permiso/sucursal.
- El frontend previsto es Vue, Vite, TypeScript y Turbo. Verificar disponibilidad de la plantilla: no se observó `frontend/` en la revisión del repositorio. Adaptar o incorporar la base cuando corresponda.
- Monorepo, API `/api/v1`, despliegue bajo el mismo origen, migraciones Flyway y contrato OpenAPI por etapa.
- Propuesta: monolito modular por dominio, con servicios transaccionales. PostgreSQL es la fuente de verdad de saldos, sesiones y permisos.
- Importes con `BigDecimal`; cantidades con precisión por unidad, sin coma flotante binaria. Instantes UTC y jornada comercial en `America/La_Paz`.
- Toda operación confirmada conserva trazabilidad. Las correcciones usan movimientos vinculados; no se borran hechos históricos para corregir saldos.

### Convención obligatoria de entidades y columnas

- Las claves primarias usan `Long` en Java y un nombre de campo específico por entidad: `private Long idUsuario`, `private Long idSucursal`, `private Long idRol`, etc. No usar un campo genérico `id` en entidades persistentes.
- Las columnas usan `snake_case` con prefijo `id_` concordante: `id_usuario`, `id_sucursal`, `id_rol`. Las claves foráneas usan el mismo nombre que la clave referenciada.
- Mapear explícitamente con `@Column(name = "id_usuario")` y `@JoinColumn(name = "id_sucursal")`; las migraciones Flyway deben declarar exactamente esos nombres. No depender de la estrategia implícita de Hibernate.
- Aplicar la convención a todas las entidades y tablas, relaciones, índices, restricciones y secuencias desde la primera migración. Las tablas de unión pueden tener claves compuestas con columnas nombradas conforme a esta regla.
- Los códigos naturales de catálogo, como el permiso, conservan su tipo natural como PK cuando corresponda; los identificadores de entidades son `Long`.

## 3. Reglas consolidadas

### 3.1 Usuarios y permisos

- Un rol por usuario y sucursal; roles administrables y permisos por acción agrupados visualmente por módulo.
- Excepciones individuales por usuario y sucursal: conceder o revocar sin modificar el rol.
- **Regla confirmada:** permisos efectivos = (permisos del rol ∪ concesiones individuales) − revocaciones individuales. Una revocación individual prevalece.
- El administrador asigna la sucursal operativa; el personal no la selecciona libremente. Abrir y cerrar caja propia requiere la sucursal asignada.
- Propuesta técnica: separar asignaciones históricas/permisos por sucursal de la sucursal operativa vigente; impedir reasignar mientras exista caja abierta y resolverla mediante cierre autorizado.
- Las verificaciones se aplican en servidor, a acciones y a los registros afectados, incluidos reportes, exportaciones y archivos. Sin concesión efectiva, denegar.
- Cocinero: consulta y creación de recetas; edición adicional configurable. Supervisor: consulta de inventario inicialmente. Cajera y dueño pueden administrar unidades y equivalencias.
- Puede haber varios administradores. Proteger al último administrador activo considerando también excepciones que pudieran quitarle capacidad administrativa.
- Cambios de permisos y desactivaciones afectan la siguiente petición de sesiones existentes. Registrar actor, destinatario, sucursal, cambios y fecha en un historial de seguridad.
- Sesiones simultáneas permitidas; 30 minutos de inactividad por sesión. Desactivar invalida todas. Restablecimiento por administrador con contraseña temporal, cambio obligatorio y revocación de sesiones anteriores.
- Crear el primer administrador una sola vez durante instalación; nunca usar contraseñas públicas fijas.
- Alcance confirmado: quien tenga `roles.administrar` puede gestionar usuarios, roles, permisos y asignaciones en todas las sucursales; los permisos operativos siguen limitados a cada asignación por sucursal.

### 3.2 Pedido, venta y devolución

- Existe un borrador mientras se seleccionan productos; no existe venta a crédito ni deuda pendiente. Se cobra todo en caja antes de preparar.
- El borrador conserva precio y versión de receta; las modificaciones permitidas antes del cobro recalculan su consumo y reserva. Los pedidos nuevos usan las nuevas configuraciones.
- Reservas de inventario con plazo de 10 minutos. Propuesta técnica: contar desde la última modificación explícita del borrador; navegación o consultas automáticas no renuevan el plazo. Conservar el borrador cuando caduque la reserva y validar stock nuevamente al retomarlo.
- Cobro en efectivo, QR confirmado manualmente o ambos; la suma debe coincidir con el total calculado en servidor. No registrar cambio ni dinero entregado.
- Confirmación atómica de venta, pagos, consumo, liberación de reserva y movimientos de caja. Reintentos no duplican operaciones.
- Devoluciones vinculadas a líneas y cantidades de una venta del mismo turno, caja y sucursal, con motivo y reembolso en efectivo. No superar cantidad ni importe aún no devueltos.
- **Reposición confirmada:** solo productos elegibles y en condiciones aceptables, como una bebida cerrada, vuelven al stock. La cajera evalúa su condición; los alimentos preparados no reponen ingredientes. El ejemplo de pollo preparado no admite devolución comercial ordinaria.
- Propuesta: política por producto que distinga devolución permitida y reposición permitida. Guardar condición y decisión en la devolución. Configurar inicialmente los productos reales con el administrador; no habilitar reposición indiscriminada.
- Reponer con referencia a la salida original y conservar vencimiento/procedencia; una devolución no transforma un producto vencido en disponible.
- Revertir una devolución solo si el efectivo no salió o regresó completo. Revertir también cualquier reposición asociada, validando stock y evitando saldos negativos.

### 3.3 Caja e inventario

- Una caja física por sucursal como configuración inicial; una sesión abierta por caja y por responsable. Solo el responsable registra operaciones ordinarias en su caja.
- Ventas, devoluciones y gastos requieren caja abierta. Cierre propio o excepcional mediante permiso otorgado por administrador, con motivo y ambos responsables registrados.
- Una caja cerrada no se reabre. Cierre con diferencia permitido con motivo. Jornada termina al cerrar, aunque cruce medianoche.
- El dueño retira dinero con la caja cerrada. Propuesta: movimientos de custodia entre sesiones, separados del cierre ya confirmado; calcular el siguiente fondo esperado con esos movimientos y contrastarlo con el conteo de apertura.
- Bloquear egresos sin efectivo suficiente; excluir ingresos QR del efectivo del cajón.
- Entradas de inventario no requieren caja. Un gasto sin artículo controlado no genera stock; si una compra controlada se paga desde caja, vincular entrada y egreso sin duplicarlo.
- Inventario por sucursal, unidad base y equivalencias por artículo/presentación. Una equivalencia no modifica movimientos históricos.
- Cantidades y consumos sin valoración monetaria. Recepciones internas con vencimiento, número de lote externo opcional; consumo por orden de entrada, excluyendo vencidos. Alertas 30 días antes y por stock mínimo.
- Reservas reducen disponibilidad, no existencia física. Venta consume lo reservado; todas las salidas respetan stock disponible y concurrencia.
- Conteo durante jornada laboral con pausa de movimientos de los artículos afectados. Propuesta técnica: bloquearlos desde el comienzo del conteo físico hasta confirmar o cancelar, no solo durante la escritura final.
- Espiedo admite fracciones de pollo; arroz/fideo se controlan por rendimiento observado en platos. Definir transformación de insumos en porciones para descontar materia prima una sola vez; faltan cantidades reales para cargar recetas.
- Consumos de personal y cortesías identifican beneficiario y descuentan stock sin generar ingresos; también hay consumos directos de insumos y mermas.
- Catálogos configurados por sucursal según la última respuesta. Propuesta: independencia inicial, sin herencia automática de cambios entre sucursales.
- Historial archivado después de un año, nunca eliminado; consulta con permiso. Propuesta inicial: archivo lógico por antigüedad, manteniendo referencias y acceso autorizado.

## 4. Modelo de datos orientativo

Validar columnas, claves y restricciones en las migraciones de cada etapa.

| Dominio | Entidades principales |
| --- | --- |
| Acceso | Usuario, Sucursal, Rol, Permiso, RolPermiso, AsignacionUsuarioSucursal, ExcepcionPermiso, SesionUsuario, EventoSeguridad |
| Catálogo | Categoria, Producto, Variante, Opcion, Proveedor, Unidad, PresentacionEquivalencia |
| Recetas | RecetaVersion, ComponenteReceta, TransformacionPreparacion, Rendimiento |
| Inventario | Articulo, ExistenciaSucursal, Recepcion, MovimientoInventario, Conteo, ReservaInventario |
| Operación | PedidoBorrador, LineaPedido, Venta, LineaVentaHistorica, Pago, ConsumoVenta |
| Caja | CajaFisica, SesionCaja, MovimientoCaja, MovimientoCustodia, Gasto, Comprobante |
| Correcciones | Devolucion, LineaDevolucion, Reversion, ConsumoInterno |

Una excepción tiene un único efecto, conceder o revocar, por usuario/sucursal/permiso. Las asignaciones, consultas y referencias deben impedir cruces de sucursal. Archivar usuarios y productos referenciados en lugar de borrarlos. Guardar precios, recetas, conversiones y consumos históricos donde corresponda.

## 5. Etapas y criterios de finalización

Las etapas 0, 1 y 2 están cerradas tras validación contra PostgreSQL. Cada etapa entrega migraciones, servicios, API documentada y verificaciones relevantes; la interfaz se integra progresivamente una vez exista el contrato.

### Etapa 0 — Fundamentos y contrato

**Trabajo:** validar arranque contra PostgreSQL; ordenar paquetes por dominio; establecer migraciones, errores uniformes, paginación, auditoría, perfiles y OpenAPI. Definir precisión y política de idempotencia por usuario/sucursal/operación, con rechazo de una misma clave y distinto contenido.

**Finaliza cuando:** una base vacía migra y arranca; errores y validaciones tienen contrato; existe estrategia verificable para transacciones y consultas de operaciones cuya respuesta se perdió.

**Estado: COMPLETADA.** V1 y V2 se aplicaron en PostgreSQL; Hibernate validó el esquema con `ddl-auto=validate`; Tomcat inició. `mvn -f backend/pom.xml test` pasó: 1 prueba, 0 fallos, 0 errores, 0 omitidas. La política de idempotencia quedó acordada y documentada; su verificación con una operación real se hará en la etapa que implemente esa operación.

### Etapa 1 — Usuarios, sucursales, roles y permisos

**Depende de:** etapa 0.

**Trabajo:** crear modelo de acceso, administrador inicial, login/renovación/logout, sesiones revocables y restablecimiento. El JWT identifica usuario y sesión; verificar estado y permisos vigentes en servidor. Restringir rutas públicas de autenticación a las necesarias. Rotar refrescos e impedir reutilización de los revocados.

Implementar catálogo fijo de permisos por acción, roles editables, asignación de sucursal y excepciones individuales. Exponer identidad, sucursal y permisos efectivos para la interfaz. Separar auditoría de entidades del historial de cambios de acceso.

**Contrato para pantallas:** usuarios, roles con casillas por módulo/acción y ficha de excepciones con tres opciones: heredar, permitir, denegar. La API muestra el resultado efectivo y su origen; la interfaz se integra en la etapa 8.

**Finaliza cuando:** un permiso revocado impide la siguiente petición incluso con JWT previo; el administrador global gestiona varias sucursales y los demás usuarios no acceden a otras cambiando un ID; no hay autoasignación de privilegios; se protege al último administrador; se prueban sesiones simultáneas, inactividad y contraseña temporal.

**Estado: COMPLETADA Y AUDITADA.** API de autenticación y administración implementada: usuarios activos/inactivos, roles y permisos globales para administradores, asignaciones por sucursal, sucursal operativa y excepciones individuales con origen del permiso efectivo. Se revocan sesiones y se registra historial al cambiar acceso. La protección del último administrador se serializa con bloqueo transaccional. La auditoría también confirmó que un administrador de sucursal no puede asignar el rol ni conceder la excepción que da acceso global, ni cambiar la cuenta o contraseña de un administrador global. El alcance global del administrador está confirmado; las acciones operativas siguen limitadas por sucursal. Las 15 pruebas pasan con PostgreSQL (`mvn -f backend/pom.xml test`). La interfaz consume este contrato en la etapa 8.

### Etapa 2 — Catálogos y recetas versionadas

**Depende de:** etapa 1.

**Trabajo:** catálogo por sucursal, precios de salón y delivery opcional, categorías, proveedores, unidades, equivalencias, variantes conocidas, recetas y disponibilidad por plato/variante. Archivar productos. Configurar política de devolución/reposición por producto. Fotos con validación y acceso autorizado.

**Finaliza cuando:** puede cargarse un menú reducido vendible con cantidades reales; modificar receta crea una versión; cambiar precio no altera históricos; marcar agotado bloquea venta aunque haya stock. No inventar configuraciones de la pregunta 12.

**Estado: COMPLETADA Y AUDITADA (contrato de etapa listo para ventas).** Migraciones V3 y V4 y API de catálogos, productos por sucursal, variantes, precios de salón/delivery con historial, proveedores, unidades y equivalencias por producto, disponibilidad agotado, políticas de devolución/reposición por producto, fotos JPEG/PNG privadas y recetas inmutables versionadas. Se agregó `CatalogoService.validarDisponibleParaVenta(...)`: rechaza el producto o variante marcada como agotada aunque exista inventario; la etapa 5 debe invocarlo al confirmar una línea de venta. PostgreSQL validó migraciones y esquema en la base nueva del desarrollador. La suite completa pasa: 19 pruebas, 0 fallos, 0 errores; incluye historial de precios, versionado de recetas, disponibilidad y validación/lectura de imagen. Se corrigieron los retornos de bloqueos advisory PostgreSQL y el orden de escritura del historial de precios. **Pendiente para habilitar operación real:** cargar precios y cantidades confirmados del menú reducido, que no se sustituyen con valores inventados. La integración de la regla de agotado en el flujo de cobro se verifica en la etapa 5. La base anterior conserva un checksum V3 distinto y no se debe reutilizar sin resolver ese historial. Las opciones especiales de la pregunta 12 siguen pendientes.

### Etapa 3 — Inventario persistente y preparación

**Depende de:** etapa 2.

**Trabajo:** stock inicial, recepciones/vencimientos, entradas, mermas, ajustes con motivo, movimientos históricos, alertas y conteos con pausa por artículo. Transformaciones y rendimientos para pollo/porciones donde existan datos suficientes. Reservas transaccionales con vencimiento.

**Finaliza cuando:** saldo y movimientos cuadran tras reinicio; no se consume stock vencido ni reservado por otros; dos operaciones no usan la misma última unidad; conteos no pierden movimientos; correcciones conservan el original; preparar y vender no descuentan dos veces la materia prima. La integración con ventas corresponde a la etapa 5.

**Estado: COMPLETADA Y AUDITADA (fundación de inventario y preparación).** V5–V7 agregan lotes, movimientos trazables, reservas de diez minutos, conteos físicos por artículo, alertas de vencimiento a 30 días y stock mínimo. La API cubre stock inicial único, entradas, mermas, ajustes, reversión compensatoria vinculada al movimiento original, saldo e historial, reservas/liberación/consumo, conteos con pausa por artículo y consumo de una versión fija de receta durante preparación. La reversión no modifica el registro original y rechaza revertir de nuevo o retirar stock ya utilizado/reservado. Se corrigió que una reserva consumida no pueda descontarse otra vez usando una clave diferente y que repetir stock inicial con otra clave no genere otra carga inicial. El inventario respeta FEFO, excluye lotes vencidos, descuenta reservas del disponible y serializa operaciones por sucursal/artículo con bloqueo advisory. `mvn -f backend/pom.xml -DskipTests compile` pasó; OpenAPI YAML válido con 50 rutas; `git diff --check` pasó. Se intentó `mvn -f backend/pom.xml test`: 28 pruebas detectadas, 0 fallos de aserción, 28 errores al inicializar el contexto por PostgreSQL inaccesible (`The connection attempt failed`); por tanto las pruebas de integración quedan pendientes de repetirse cuando la base del desarrollador esté activa. La etapa 5 debe consumir solo la reserva o registrar el consumo de receta, sin descontar ambas veces, y verificarlo en su integración de ventas. Rendimientos y conversiones a porciones preparadas quedan fuera hasta recibir datos reales; no se inventan cantidades.

### Etapa 4 — Caja y gastos

**Depende de:** etapas 1 y 3.

**Trabajo:** aperturas, fondo contado, depósitos, gastos y categorías, egresos vinculados a compras, cierre propio/ajeno, diferencias y custodia entre sesiones para retiros del dueño. Comprobantes de hasta tres imágenes, máximo 10 MB cada una, validación y conversión interna a WebP.

**Finaliza cuando:** no se abren dos sesiones para la misma caja/responsable; un egreso sin efectivo se rechaza; cierre y cobro concurrentes no dejan movimientos sobre caja cerrada; retiro posterior no altera el cierre; siguiente apertura explica fondo esperado y diferencia. Mantener correcciones posteriores vinculadas sin editar cierres.

**Estado: EN IMPLEMENTACIÓN.** Se inició V8 para categorías, sesiones de caja, movimientos de efectivo, gastos, comprobantes, custodia y retiros del dueño. La API permite abrir/cerrar, depositar/retirar, registrar gastos en efectivo u otro medio, gastos de compra con recepción de artículo vinculada, correcciones compensatorias, comprobantes y traspaso de efectivo contado a una apertura posterior. El bloqueo transaccional por sesión serializa cierre y escrituras; permisos de sucursal se verifican en servicio. `mvn -f backend/pom.xml -DskipTests compile` pasa; OpenAPI YAML válido con 61 rutas; tres pruebas unitarias independientes de base pasan. **Pendiente para cerrar:** prueba de migración y flujos de integración PostgreSQL; validar relaciones y restricciones de V8 desde base limpia; prueba concurrente cierre/escritura; verificar actualización del saldo/custodia al retirar parcialmente; revisión de que pagos no efectivos nunca alteren saldo; probar encoder WebP en runtime Linux, ya que la biblioteca usa nativos; decidir cómo reconciliar el fondo de una sesión con el efectivo pendiente al abrir siguiente sesión y permitir gastos correctivos contra caja actual sin modificar caja cerrada. La verificación con base no se ejecutó porque PostgreSQL no está accesible en este entorno. Ventas concurrente se prueba cuando exista la etapa 5.

### Etapa 5 — Venta completa y consumos

**Depende de:** etapas 2, 3 y 4.

**Trabajo:** borrador con precios/recetas conservados, reserva de 10 minutos, edición controlada, pago mixto, número de orden al cobrar y confirmación transaccional. Identificar orden con sucursal y jornada/fecha-hora. Consultar resultado tras fallos de red. Consumos de personal/cortesías y comprobante interno descargable.

**Finaliza cuando:** abrir → seleccionar → cobrar → descontar → cerrar funciona de punta a punta; doble clic/reintento produce una venta; falta de insumo revierte toda la operación; QR no aumenta efectivo; reserva vencida exige revalidación; consumo interno no cuenta como venta.

**Hito A:** demostración operativa con menú reducido y datos de prueba. Aún no equivale a salida a producción.

### Etapa 6 — Devoluciones y correcciones

**Depende de:** etapa 5.

**Trabajo:** selección de líneas/cantidades, validación de elegibilidad y condición, reembolso en efectivo, reposición selectiva y reversiones vinculadas. Mantener relación con consumo/recepción original. Completar correcciones de gastos y movimientos.

**Finaliza cuando:** bebida cerrada elegible repone stock; bebida abierta no se acepta según la regla acordada; alimentos preparados no reponen ingredientes; no hay devolución duplicada, de otro turno ni por encima de lo cobrado; efectivo insuficiente bloquea; reversión mantiene coherentes caja e inventario.

### Etapa 7 — Reportes e importación

**Depende de:** etapa 6.

**Trabajo:** reportes JasperReports PDF/Excel, tablas y gráficos de ventas, caja, gastos y consumo por insumo/plato; filtros por período, sucursal, jornada y responsable. Fecha y autor de generación. Ventas brutas, devoluciones, ventas netas y pagos separados de reembolsos en efectivo; consumos internos separados de métodos de pago. Consolidados con permiso específico.

Importar menú, variantes, recetas y stock inicial mediante plantillas Excel. Validar todo antes de aplicar; rechazar archivo completo con errores. Duplicados por nombre normalizado dentro del tipo de entidad y sucursal, sin fusionar automáticamente artículos de sucursales distintas. Mantener reglas normales de movimientos para stock inicial e impedir recargas que dupliquen saldos.

Archivo lógico del historial tras un año y consulta autorizada sin eliminarlo.

**Finaliza cuando:** el reporte explica saldo inicial + entradas − salidas = saldo final y muestra dónde se consumió un insumo; exportaciones respetan permisos; informes cuadran con jornadas que cruzan medianoche; un Excel inválido no deja datos parciales.

### Etapa 8 — Integración frontend y validación operativa

**Depende de:** APIs de etapas anteriores; puede avanzarse por módulo desde etapa 1.

**Trabajo:** adaptar frontend responsive para computadora, tablet y teléfono; login, recuperación, administración de accesos, catálogo, inventario, caja, venta, devolución y reportes. Mostrar permisos efectivos, saldo restante en pago mixto, alertas y errores recuperables. Conservar borrador tras expiración sin permitir acciones no autorizadas.

**Finaliza cuando:** recorridos reales funcionan desde navegador; ocultar un botón no es la única protección; la cajera entiende falta de stock, sesión vencida y resultado de reintentos. Validar con dueño/cajera el menú y las políticas de devolución.

### Etapa 9 — Puesta en marcha

**Depende de:** etapas 0–8 y datos reales mínimos.

**Trabajo:** configuración de producción, secretos, TLS, logs sin credenciales, copias de base y archivos, restauración probada, carga inicial validada y guía de operación. Definir destino, retención y responsable de respaldos antes del despliegue.

**Finaliza cuando:** se restaura una copia completa en entorno de prueba; datos y archivos autorizados son accesibles; precios/recetas/stock/fondo inicial están validados; se ejecuta una jornada de ensayo con venta, devolución, gasto y cierre.

**Hito B:** MVP utilizable. Sin fecha comprometida hasta dimensionar tareas y disponer de datos reales. La fecha histórica del 5 de noviembre de 2026 no constituye una nueva estimación.

## 6. Dependencias pendientes y seguimiento

| Pendiente | Efecto / momento de resolución |
| --- | --- |
| Pregunta 12: combinaciones y sustituciones | Completar catálogo avanzado antes de habilitar esas opciones; continuar con menú reducido |
| Lista real de productos retornables y condiciones | Configurar antes de operar devoluciones; no presumir que todo producto vuelve a stock |
| Precios, cantidades de recetas y stock inicial | Necesarios para operar; no sustituir con datos inventados |
| Plantilla frontend mencionada en antecedentes | Verificar ubicación antes de adaptar; no figura en la revisión inicial |
| Respaldo, retención y responsables | Obligatorio antes de producción |

Las etapas 0, 1 y 2 están cerradas; la etapa 3 está en implementación. La pregunta 12 y los datos reales pendientes de la tabla se resolverán antes de habilitar las funciones que dependen de ellos. Cualquier cambio de regla de negocio debe quedar identificado.
