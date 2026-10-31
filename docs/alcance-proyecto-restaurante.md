# Alcance del sistema de restaurante

## 1. Propósito

Definir el alcance funcional y técnico de un sistema para un restaurante de comida rápida, empezando por el backend. El sistema debe permitir administrar el menú, registrar ventas y gastos, y mantener un inventario persistente con historial de movimientos.

Este documento es una base de descubrimiento: las preguntas de la sección 9 deben responderse con el negocio antes de cerrar el diseño y priorizar la implementación.

## 2. Decisiones conocidas

- El sistema expondrá una **API REST**.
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
4. Relacionar platos con recetas para descontar existencias cuando el negocio lo requiera.
5. Registrar gastos y consultar resúmenes básicos de ingresos y egresos.
6. Dar al frontend una API REST documentada, validada y estable.

## 5. Propuesta de módulos backend

### 5.1 Menú y catálogo

- Crear, consultar, actualizar y archivar platos.
- Datos iniciales: nombre, descripción, precio y disponibilidad; imagen opcional, pendiente de decisión.
- Guardar el precio aplicado en cada línea de venta como dato histórico.
- Permitir categorías, modificadores y combos solo si el descubrimiento confirma su necesidad.

### 5.2 Inventario

- Administrar artículos con unidad de medida, existencia actual y mínimo opcional.
- Registrar entradas, salidas, ajustes y consumos asociados a ventas.
- Consultar saldo e historial por artículo y período.
- Persistir cada operación en la base de datos.
- Guardar saldo y movimiento dentro de una transacción para evitar inconsistencias.
- Definir si se permiten existencias negativas y quién puede hacer ajustes.

### 5.3 Recetas y consumo

- Configurar componentes y cantidades por plato cuando se quiera descontar inventario automáticamente.
- Calcular el consumo al registrar una venta, usando una unidad y regla de redondeo acordadas.
- Rechazar la venta completa si no hay stock suficiente, o aplicar la política alternativa que defina el negocio.
- Mantener una referencia a los movimientos generados por cada venta y anulación.

### 5.4 Ventas y caja

- Registrar una venta con productos, cantidades, importes calculados por el servidor y forma de pago informativa.
- No procesar ni almacenar datos de tarjetas mientras no exista integración autorizada con un proveedor.
- Consultar ventas por fecha, estado, cajero y forma de pago si esos datos se habilitan.
- Anular con trazabilidad y reversión de inventario según reglas aprobadas; no borrar ventas históricas.
- Manejar caja/turnos (apertura, retiros, cierre y diferencias) solo si se incluye en el alcance.

### 5.5 Gastos e informes

- Registrar gastos con importe, fecha, categoría y descripción.
- Consultar ventas, gastos y diferencia en un período.
- Definir si informes son por fecha de operación o fecha de registro y cómo tratar anulaciones.
- Considerar estos resultados como control operativo; requisitos contables/fiscales deben aclararse por separado.

### 5.6 Usuarios, permisos y auditoría

- Identificar los roles necesarios (por ejemplo, administrador y cajero).
- Restringir operaciones por rol si corresponde.
- Registrar quién creó ventas, gastos y ajustes.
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
7. **Recetas:** consumo de inventario y reversión al anular, si se aprueba para MVP.
8. **Finanzas:** gastos, cierres e informes básicos priorizados.
9. **Acceso y operación:** autenticación/autorización, auditoría, respaldos y configuración de producción.
10. **Contrato frontend-backend:** publicar OpenAPI y acordar CORS, sesión/tokens y manejo de errores antes de implementar el frontend.

## 9. Preguntas para determinar el alcance

### A. Negocio y operación

1. ¿Cómo se llama el restaurante y el sistema será para una sola sucursal?
2. ¿Hay otras sucursales previstas en el corto plazo?
3. ¿Quiénes usarán el sistema y cuántas personas aproximadamente?
4. ¿Qué tareas realiza hoy la cajera desde que inicia hasta que termina su turno?
5. ¿Qué problema es prioritario resolver primero: menú, stock, ventas, caja o gastos?
6. ¿Qué operaciones deben poder realizarse desde el primer día del MVP?
7. ¿Qué dispositivos usarán: computadora, tablet o teléfono?
8. ¿El sistema debe funcionar si se cae temporalmente internet o la red local?
9. ¿Qué volumen aproximado de ventas y productos manejan por día?
10. ¿Hay horarios, turnos o días de operación que deban reflejarse en reportes?

### B. Menú y productos

11. ¿Qué campos debe tener cada plato además de nombre, descripción y precio?
12. ¿Se necesita subir una foto por plato? ¿Se guardará en el servidor o en un servicio de archivos?
13. ¿Los platos se agruparán en categorías (hamburguesas, bebidas, acompañamientos, etc.)?
14. ¿Se necesitan tamaños, variantes o modificadores (extra queso, sin cebolla, tamaño grande)?
15. ¿Se venden combos con precio propio y componentes de inventario?
16. ¿Un plato puede tener más de un precio (salón, para llevar, delivery)?
17. ¿Se requiere habilitar/deshabilitar temporalmente un plato agotado?
18. ¿Al retirar un plato del menú se debe archivar conservando el historial?
19. ¿Quién puede cambiar precios y se debe guardar quién/cuándo lo hizo?
20. ¿Se requiere importar el menú actual desde una hoja de cálculo?

### C. Inventario

21. ¿Qué cosas se controlarán: ingredientes, bebidas envasadas, empaques, productos terminados u otros?
22. ¿Se manejarán insumos por unidad, peso, volumen o varias unidades para un mismo artículo?
23. ¿Qué unidades de medida necesitan (unidad, botella, caja, gramo, kilogramo, mililitro, litro)?
24. ¿Hace falta convertir automáticamente, por ejemplo cajas a botellas o kilogramos a gramos?
25. ¿El saldo inicial se cargará manualmente al comenzar a usar el sistema?
26. ¿Qué significa el ejemplo de seis botellas: saldo fijo que se conserva o saldo que cambia cuando se venden?
27. ¿Cada entrada debe registrar proveedor, costo, factura o fecha de vencimiento?
28. ¿Se necesitan lotes, vencimientos o alertas de productos próximos a vencer?
29. ¿Se manejarán desperdicios, consumo interno, cortesías y devoluciones como motivos separados?
30. ¿Quién podrá registrar ajustes de inventario y se exigirá un motivo?
31. ¿Se debe impedir que una salida deje el saldo negativo?
32. ¿Qué nivel mínimo debe disparar una alerta de reposición y cómo se notificará?
33. ¿Se necesita historial de inventario valorizado y costo promedio por artículo?
34. ¿Se controlarán inventarios por sucursal o ubicación física?
35. ¿Se requiere conteo físico/cierre de inventario y comparación con el saldo del sistema?

### D. Recetas y ventas

36. ¿Cada plato debe tener receta para descontar ingredientes automáticamente?
37. ¿Quién definirá cantidades por receta y con qué unidades se expresarán?
38. ¿Las recetas tendrán versiones para preservar la fórmula usada en ventas anteriores?
39. ¿Qué debe ocurrir si falta stock: bloquear venta, permitirla con advertencia o descontar hasta cero?
40. ¿La venta se registra al confirmar el pedido o al completar el pago/entrega?
41. ¿Se registrarán ventas por plato, por combo y por modificadores?
42. ¿Se necesita identificar cada venta con número de orden o número de ticket?
43. ¿Qué métodos de pago se registrarán (efectivo, transferencia, tarjeta externa, QR u otros)?
44. ¿Se requiere dividir una venta entre varios métodos de pago?
45. ¿Se registrará el importe recibido y el cambio calculado para pagos en efectivo?
46. ¿Se emitirán recibos o facturas? ¿Qué requisitos legales y fiscales aplican en el país?
47. ¿Quién puede anular una venta y debe quedar un motivo obligatorio?
48. ¿Al anular una venta se debe devolver automáticamente el inventario consumido?
49. ¿Cómo se tratarán descuentos, promociones, propinas, impuestos y cargos de delivery?
50. ¿Se necesita buscar ventas por fecha, cajero, número de orden, producto o método de pago?

### E. Caja y finanzas

51. ¿Se necesita apertura y cierre de caja por turno?
52. ¿El sistema debe calcular el efectivo esperado y registrar el efectivo contado?
53. ¿Se anotarán retiros, ingresos manuales, fondos iniciales o depósitos durante el turno?
54. ¿Qué tipos/categorías de gastos necesita registrar el negocio?
55. ¿Los gastos requieren comprobante o imagen adjunta?
56. ¿Qué moneda se usará y se aceptan pagos en más de una moneda?
57. ¿Qué informes son imprescindibles (resumen diario, por turno, por producto, gastos, utilidad estimada)?
58. ¿Los informes deben poder descargarse en CSV, Excel o PDF?
59. ¿Cómo se deben considerar ventas anuladas, devoluciones y descuentos en los totales?
60. ¿Se necesita conocer utilidad estimada usando costo de recetas/insumos o solo ventas menos gastos registrados?

### F. Usuarios, seguridad y auditoría

61. ¿Qué roles existirán (administrador, cajero, cocina, encargado de inventario, contador)?
62. ¿Qué operaciones puede realizar cada rol?
63. ¿Cada trabajador tendrá una cuenta individual o habrá una cuenta compartida por caja?
64. ¿Cómo iniciarán sesión: correo/contraseña, usuario/PIN u otro método?
65. ¿Se necesita recuperar contraseña o desactivar usuarios desde administración?
66. ¿Qué acciones deben quedar auditadas y cuánto tiempo se conserva el historial?
67. ¿Se necesita cerrar sesión automáticamente tras inactividad?

### G. Tecnología y operación

68. ¿Dónde se ejecutará el sistema: computadora local, servidor del restaurante o nube?
69. ¿Ya existe un proveedor/servidor para PostgreSQL o se necesita definirlo?
70. ¿Qué presupuesto y experiencia hay para operar base de datos, almacenamiento de imágenes y respaldos?
71. ¿Cada cuánto se respaldarán los datos y quién probará su restauración?
72. ¿Qué zona horaria y formato de fecha deben mostrarse en reportes?
73. ¿Qué disponibilidad se espera y cuánto tiempo de interrupción es aceptable?
74. ¿Se necesitará integrar impresora de tickets, lector de códigos o cajón de dinero?
75. ¿Qué tecnología se prefiere para el frontend y cómo se desplegará junto al backend?
76. ¿El frontend y backend tendrán dominios distintos? Esto determina CORS y parte de la estrategia de sesión.
77. ¿Hay una fecha objetivo o un presupuesto máximo para el MVP?
78. ¿Quién será responsable de validar las reglas y aceptar cada fase?

## 10. Criterios de aceptación iniciales propuestos

- Un plato puede crearse con nombre, descripción y precio, y luego consultarse y editarse mediante la API.
- Un artículo puede recibir una entrada de seis botellas y tanto el saldo como el movimiento siguen disponibles después de reiniciar el backend.
- Cada ajuste de inventario deja fecha, cantidad y motivo consultables.
- Una venta conserva el precio unitario y el total aplicados en ese momento.
- El registro de venta no requiere pasarela de pago.
- El frontend podrá descubrir operaciones y formatos mediante documentación OpenAPI.
- Las decisiones pendientes de negocio se resuelven antes de fijar reglas de descuento automático, anulaciones, impuestos y cierres de caja.

## 11. Próximo paso

Responder primero las preguntas 1–10, 21–26, 30–33, 36–49, 51–60 y 61–65. Con esas respuestas se puede delimitar un MVP y crear historias de usuario, modelo de datos y contrato inicial de endpoints. Después se puede mover el proyecto a `backend/` y acordar las herramientas del frontend sin mezclar sus dependencias.
