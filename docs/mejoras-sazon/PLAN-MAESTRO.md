# Sazón · Plan maestro de experiencia y operación

**Inicio rápido para AGY** · Empezar por [E00](#e00). La primera entrega funcional es abrir caja y vender desde Ventas, sin perder el pedido. Este archivo es el punto de entrada y seguimiento. Sus etapas E00–E16 son mejoras sobre el sistema existente y tienen numeración independiente del plan técnico original.

**Estado inicial** · Planificación aprobada. Implementación pendiente. El único cambio autorizado al redactar este documento fue crear el plan. Para ejecutar cada bloque sigue [AGENTS.md](../../AGENTS.md), especialmente sus secciones 4–6. No interpretes una casilla como autorización para editar, publicar o modificar datos.

## Cómo retomar el trabajo

1. Lee el último registro al final del archivo, la primera casilla pendiente y sus dependencias. Revisa `git status` y preserva el trabajo en curso. Contrasta el código actual con la [guía de arquitectura](../guia-arquitectura-y-desarrollo.md), las reglas §3 y etapas §5 del [plan consolidado](../plan-implementacion-por-etapas.md), los [contratos](../contratos-tecnicos-etapa-0.md) y [OpenAPI](../../backend/openapi/openapi.yaml).
2. Antes de implementar, presenta al usuario un bloque acotado con actor, recorrido antes y después, componentes que reutilizarás, archivos, migraciones, permisos, rutas, pruebas y exclusiones. Espera su aprobación explícita. Si una decisión comercial sigue abierta, formula la pregunta concreta y continúa con lo independiente ya autorizado.
3. Para cambios de varias capas usa `restaurante-feature-integral`. Suma `restaurante-frontend-vben` y `restaurante-ui-comercial` para pantallas, `restaurante-backend-modulo` para servicios, `restaurante-integracion-api` para contratos y `restaurante-base-datos` para persistencia. Las guías están en [.agents/skills](../../.agents/skills/).
4. Implementa una tarea completa y revisa su diff. Registra evidencia, dudas y próximo paso. Separa lo leído, lo implementado y lo comprobado por el usuario. Marca una etapa completa solo cuando cumpla sus criterios y los controles comunes. Las verificaciones y el arranque corresponden al usuario.

## Tablero y orden recomendado

| Hecho | Etapa | Depende de | Entrega observable |
| --- | --- | --- | --- |
| [x] | [E00](#e00) | — | Inventario de recorridos y brechas |
| [x] | [E01](#e01) | E00 | Entrada por perfil y navegación contextual |
| [x] | [E02](#e02) | E01 | Venta y pendientes en el mismo puesto |
| [x] | [E03](#e03) | E02 | Caja y cobro sin abandonar Ventas |
| [x] | [E04](#e04) | E02 | Disponibilidad y agotados desde la carta |
| [x] | [E05](#e05) | E04 | Inventario y producción desde el artículo |
| [ ] | [E06](#e06) | E03, E04 | Precios y origen de venta por canal |
| [ ] | [E07](#e07) | E03, E05 | Despacho y actualización entre puestos |
| [ ] | [E08](#e08) | E07 | Pantalla de retiro para clientes |
| [x] | [E09](#e09) | E03, E07 | Comprobantes e impresión recuperable |
| [ ] | [E10](#e10) | E04–E06, reglas I05 | Configuración y venta de combinaciones |
| [ ] | [E11](#e11) | E01, E03 | Cambio de operador seguro |
| [ ] | [E12](#e12) | E03, E05, E06 | Conciliación y resultados por canal |
| [x] | [E13](#e13) | E12 | Inicio gerencial con acciones |
| [ ] | [E14](#e14) | E05, E07 | Avisos accionables y sin duplicados |
| [x] | [E15](#e15) | E03, E07 | Recuperación ante cortes |
| [ ] | [E16](#e16) | Entregas anteriores | Evaluación final y pendientes explícitos |

**Orden de valor.** Entrega E00–E03 primero. Después prioriza E04–E07 según la operación. E08–E15 pueden avanzar cuando estén listas sus dependencias. No detengas la mejora de caja porque falte definir promociones o comprar una impresora.

## Criterio de diseño

**Una tarea, un punto de partida, un resultado claro.** Reduce acciones evitables según frecuencia, riesgo y contexto. No hay límite universal de pasos. Una revisión necesaria para evitar una pérdida de dinero o stock tiene valor. No escondas varias decisiones en un formulario enorme para aparentar menos pasos.

- En tareas frecuentes deja la acción junto al objeto afectado. Reutiliza la sucursal, turno y producto ya conocidos. Recuerda filtros y posición al volver. No preconfirmes pagos, autorizaciones o cantidades críticas.
- En tareas complejas separa captura, revisión y confirmación cuando ayude a detectar errores. Permite volver sin perder datos. Muestra el efecto antes de confirmar una devolución, merma o cierre.
- Abre un panel contextual para una acción breve. Si exige comparación extensa, usa una vista dedicada que conserve el origen y ofrezca retorno. Evita diálogos encadenados, botones equivalentes y un tablero que muestre todos los módulos a todos los usuarios.
- Mantén accesos especializados a cocina, inventario y administración. El cajero debe poder resolver sus tareas habituales sin recorrerlos. **Fuera de alcance** gestión de mesas, planos, ocupación y QR de mesa. Conservar el QR como medio de pago.
- Producto **Sazón**, marca del negocio configurable por separado. Naranja inicial y paleta Vben seleccionable. Derivar superficies, foco, selección y acciones del tema. Mantener estados con texto e icono. Respetar contraste, teclado, claro/oscuro y controles táctiles de al menos 44 px para acciones frecuentes.

### Qué medir en E00 y repetir en cada entrega

Desde el puesto ya autenticado mide el mismo caso antes y después. Anota acciones, campos escritos, datos repetidos, cambios de módulo, tiempo, errores y si se conservó el contexto. Cuenta cada entrada o decisión real. Distingue la espera del servidor del tiempo del operador. Registra «pendiente» si falta observación. En tareas frecuentes exige retirar fricción concreta y evitar viajes obligatorios entre módulos. En tareas de riesgo exige que se pueda revisar, corregir y confirmar sin ambigüedad.

| Caso | Punto de partida | Resultado que define el fin |
| --- | --- | --- |
| Iniciar turno | Ventas sin sesión de caja | Caja abierta y carta disponible |
| Venta habitual | Carta, turno abierto | Cobro confirmado una vez y siguiente pedido disponible |
| QR y mixto | Pedido con total | Verificación explícita y efectivo conciliado |
| Gasto durante venta | Carrito a medio llenar | Gasto registrado y carrito intacto |
| Reserva y despacho | Pendientes con venta en curso | Se distingue la orden atendida y se recupera el trabajo anterior |
| Agotado o reposición | Carta o alerta de stock | El estado actualizado aparece en su origen |
| Devolución parcial | Venta localizada | Saldo restante y efecto de inventario visibles |
| Cierre con diferencia | Turno propio abierto | Motivo, arqueo y cierre histórico consultables |

## Componentes y plantilla original

**Referencia local de solo lectura solicitada por el usuario**

```text
/home/arcangel/IdeaProjects/vue-vben-admin/apps
└── web-antd/src/
    ├── adapter/component/
    ├── adapter/form.ts
    ├── adapter/vxe-table.ts
    ├── layouts/
    ├── views/demos/antd/index.vue
    ├── views/dashboard/analytics/
    └── views/dashboard/workspace/
```

La aplicación que se modifica es [frontend/apps/web-antd/src](../../frontend/apps/web-antd/src/). Todas las rutas de vistas siguientes parten de `src/views/restaurante/`. Si la plantilla externa no está en otra máquina, continúa con los adaptadores y ejemplos locales. No añadas imports absolutos hacia el otro repositorio ni una dependencia de su instalación.

**Orden para elegir componentes**

1. Busca la misma tarea en Sazón. Revisa propiedades, eventos, estados, foco, permisos y pruebas. Usa directamente el componente si ya resuelve el caso.
2. Consulta [diseño](../../.agents/skills/restaurante-frontend-vben/references/diseno-ui-ux.md), [formularios](../../.agents/skills/restaurante-frontend-vben/references/formularios-y-modales.md), [listados](../../.agents/skills/restaurante-frontend-vben/references/tablas-y-listados.md) y [punto de venta](../../.agents/skills/restaurante-frontend-vben/references/punto-de-venta.md). Busca en Ant Design Vue, Vben y en los adaptadores instalados. Contrasta con los ejemplos de **web-antd** de la plantilla original. Verifica compatibilidad de versiones y eventos antes de adaptar. Descarta datos de demostración, sesiones simuladas y APIs del ejemplo.
3. Si la misma operación está incrustada en una página, extrae su formulario o lógica compartida. Ejemplo: Caja y Ventas deben abrir el mismo formulario de apertura y compartir envío, validación e idempotencia. No copies el contenido de Caja dentro del POS.
4. Crea un componente nuevo cuando quede una necesidad concreta sin cubrir. Deja lo específico junto a su vista y lo transversal en `src/components/`. Tipar entradas y eventos, documentar por qué se creó y cubrir lógica nueva. No modifiques la plantilla externa, `frontend/packages/` ni `frontend/internal/`. No instales dependencias sin permiso.

| Necesidad | Primer lugar donde buscar |
| --- | --- |
| Carta, cobro, pendientes | `ventas/CartaVenta.vue`, `ventas/DialogoVentas.vue`, `ventas/CocinaViva.vue`, `ventas/index.vue` |
| Caja y recepción | `caja/index.vue`, `inventario/Recepciones.vue`, `src/utils/caja.ts` |
| Producto y receta | `catalogo/SelectorIconoProducto.vue`, `catalogo/EditorReceta.vue`, `src/utils/disponibilidad.ts` |
| Formularios y avisos | `src/components/formulario/`, `notificaciones-api.vue`, `servicio-no-disponible.vue` en componentes |
| Acceso, datos y formato | `src/store/sesion.ts`, `src/api/restaurante/`, `src/utils/restaurante.ts`, `src/utils/idempotencia.ts` |

## Etapas de implementación

Las rutas y permisos actuales deben contrastarse al iniciar cada etapa. Las capacidades nuevas son propuestas pendientes de aprobación. Cuando se indique «contrato nuevo», presentar DTO, método, ruta, errores, autorización, efecto transaccional y actualización de OpenAPI antes de programar. Para persistencia consultar el esquema real por MCP y el historial Flyway. Definir el siguiente número libre en ese momento.

### E00

**Auditar los recorridos.** Contrastar el tablero anterior con las vistas, controladores y contratos actuales. Clasificar cada capacidad en existente, parcial, ausente o sin verificar. La referencia externa observada con perfil de caja mostró canales diferenciados, proyección de stock y accesos a cocina y pantalla de pedidos. Una opción visible no demuestra cómo opera internamente. Trabajar con evidencia autorizada, sin credenciales en el plan.

**Salida.** Registrar por caso el rol, la sucursal, el recorrido, el obstáculo y la acción prescindible. Priorizar por frecuencia y coste de error. Identificar divergencias entre reglas documentadas, código y operación real antes de decidir. Solo análisis.

### E01

**Entrada por perfil.** Revisar `inicio/index.vue`, `src/router/routes/modules/restaurante.ts`, `src/layouts/basic.vue` y sesión. Proponer Ventas al cajero, Cocina al cocinero, Inventario al almacenero e Inicio a gerencia. Resolver por permisos efectivos. Si hay varios destinos razonables, ofrecer elección o preferencia válida. Respetar enlaces directos autorizados.

**Aceptación.** Sin bucles, rutas prohibidas ni pantallas vacías al cambiar sucursal. Probar perfil sin acceso, uno y varios perfiles. Si cocina depende de `ventas.consultar`, resolver esa dependencia explícitamente antes de ofrecer acceso independiente. No ampliar permisos por comodidad.

### E02

**Puesto de ventas.** Partir de `ventas/index.vue`, CartaVenta, CocinaViva y DialogoVentas. Mantener carta, pedido y diálogo de cobro diferenciados. Acercar búsqueda, variantes, cantidades y pendientes. Dar acceso contextual a historial, consumo interno y comprobante. El guardado previo al cobro ya existe en `prepararCobro`. No exigir un guardado adicional.

**Aceptación.** Abrir una consulta y volver conserva carrito, canal, filtros y posición. Al retomar una reserva con carrito ocupado, ofrecer regreso o resolución explícita, nunca mezclar ni descartar pedidos. Probar varios productos, sin stock, pantalla pequeña y permiso de solo consulta. Usar API actual primero.

### E03

**Caja integrada.** Mostrar estado del turno desde `api/restaurante/caja.ts`. Extraer de `caja/index.vue` apertura y registro de gasto, invocables desde Ventas según permiso y responsable. Abrir → indicar fondo → confirmar → regresar a la carta. Mantener arqueo, custodia y cierre excepcional con revisión propia. En cobro, aprovechar Exacto, billetes, QR y mixto. No añadir confirmaciones repetidas. Revalidar importe y turno en servidor.

**Aceptación.** Si otra terminal abre caja, actualizar estado sin duplicar. Si el turno cambia al cobrar, conservar pedido y explicar cómo continuar. QR exige verificación manual. Pago mixto suma el total y solo efectivo afecta al cajón. Un gasto no descarta el pedido. Probar cierre con diferencia y rechazo por falta de permiso. Reutilizar operaciones de caja y ventas actuales.

### E04

**Disponibilidad en la carta.** Revisar `ventas/CartaVenta.vue`, `utils/cocina.ts`, `utils/disponibilidad.ts` bajo src y API de catálogo. Mostrar disponibilidad actual y proyección al modificar el carrito. Considerar ingredientes compartidos, tamaños y reservas propias sin descontarlas dos veces. Separar piezas listas, en espera, agotado manual y datos desactualizados. Usar la acción de agotado por producto o variante con su permiso y una vía de restitución.

**Aceptación.** Dos platos que compiten por la última pieza no prometen ambos disponibilidad. Quitar una línea restaura la estimación. Nunca inferir una receta ausente. Si faltan datos fiables, mostrar disponibilidad desconocida y proponer consulta de proyección en servidor. Validar simultaneidad entre cajas antes de confirmar.

### E05

**Inventario y producción.** Desde una alerta o ficha ofrecer recepción, merma, ajuste, mínimo o preparación según permiso. Precargar artículo y origen. Reutilizar `inventario/index.vue`, `Recepciones.vue`, servicios de inventario, catálogo y cocina. Mantener conteo físico y revisión de lotes como recorridos especializados. En compra pagada desde caja, vincular el gasto a la recepción mediante la operación existente o proponer contrato atómico si falta.

**Aceptación.** Regresar al filtro original con saldo actualizado. Recepción sin caja cuando corresponda. Una compra genera una entrada y como máximo un egreso vinculado. Probar lote vencido, unidades incompatibles, stock insuficiente, cancelación y reversión. Sin rendimientos inventados.

### E06

**Canales comerciales.** Diferenciar origen del pedido, modalidad de entrega y medio de pago. El modelo actual usa SALON/DELIVERY. Mantener compatibilidad con ventas históricas. Permitir configurar canales por sucursal, estado, precio o recargo y referencia externa cuando proceda. Mostrar el precio resultante antes de agregar. Al cambiar canal con líneas, explicar cualquier recálculo y respetar las reglas del borrador.

**Decidir antes de construir.** Plataformas reales, base del recargo, precedencia de tarifa fija, vigencia, redondeo, comisión y liquidación. Los porcentajes de otra aplicación no son reglas de Sazón. Registrar un canal no supone integración automática con un proveedor.

**Contrato y aceptación.** Evaluar migración para configuración y precio histórico, consultas y administración de canales, referencia en pedido y venta, permisos separados de consulta y edición. Probar canal deshabilitado, producto sin tarifa, dos sucursales y cambio de precio posterior. El servidor calcula y conserva el importe aceptado.

### E07

**Cocina y despacho.** Extraer de `ventas/CocinaViva.vue` una vista de trabajo para cocina y reutilizarla en pendientes. Tomar estados y acciones de `CocinaController` y `CocinaService`. Diferenciar reserva, venta cobrada, preparación y entrega. El flujo de producción por tandas no debe crear ventas. Confirmar cualquier cambio a las reglas de preparación antes del cobro.

**Actualización.** Partir de la consulta periódica existente. Evaluar eventos SSE autenticados por sucursal si la demora observada afecta la operación. Enviar avisos de cambio y recargar el estado autorizado. Conservar consulta de respaldo, reconexión y aviso de desactualización. No enviar tokens en URL.

**Aceptación.** Dos puestos ven la misma orden tras reconectar. Un evento repetido no duplica tarjetas ni entregas. No desplazar la acción bajo el dedo al actualizar. Probar cambio de sucursal y retiro de permiso. Documentar contrato de eventos si se incorpora.

### E08

**Pantalla de retiro.** Crear vista de solo lectura para televisión con identificador de orden, preparación y listo para recoger. Acordar duración de órdenes listas, alcance del dispositivo y sonido opcional. Definir una proyección mínima en servidor y acceso limitado a la sucursal. No reutilizar la sesión de caja en una pantalla de clientes.

**Aceptación.** Sin nombres, teléfonos, precios, pagos ni controles internos en la respuesta o la pantalla. La entrega retira la orden. Probar números repetidos entre sucursales, pérdida de conexión, sesión expirada, legibilidad a distancia y avisos sonoros sin repetición. Nuevo contrato si falta la proyección.

### E09

**Comprobantes e impresión.** Revisar la ficha imprimible de Ventas y la operación de comprobante. Dar acceso tras el cobro y desde el historial. Diferenciar comprobante, ficha de reserva y comanda. Confirmar ancho de papel, impresoras, copias y si se necesita impresión automática antes de elegir tecnología. Empezar con impresión del navegador cuando cubra el caso.

**Aceptación.** Cancelar o fallar la impresión conserva el cobro. Reimprimir usa la venta original sin repetir operaciones. Revisar nombres largos, cantidades, total, QR, mixto y autorización. No presentar una ficha interna como factura fiscal.

### E10

**Combos, extras y promociones.** Consultar [aclaraciones](../aclaraciones-para-implementacion.md) y la pregunta 12 / I05. Obtener reglas explícitas de sustituciones, incompatibilidades, cantidades, precios, vigencia, acumulación de descuentos y devoluciones parciales. Mientras falten, limitarse a variantes existentes y documentar la decisión pendiente.

**Diseño.** Desde el plato abrir solo elecciones aplicables, mostrar precio y permitir editar antes de cobrar. Reutilizar catálogo, EditorReceta, pedido, reservas y devolución. Evaluar migraciones versionadas, configuración con permiso y contratos de validación y cotización.

**Aceptación.** Probar combinaciones válidas e inválidas, cambios de vigencia y stock compartido. Una promoción posterior no altera ventas previas. Cada componente consume una sola vez y la devolución respeta el saldo real.

### E11

**Operadores.** Revisar autenticación, sesión, roles, bloqueo y asignación a sucursal. Diferenciar desbloqueo personal, cambio de usuario y traspaso de responsabilidad de caja. Acordar política de terminal compartida, manejo del carrito y autorización de acciones sensibles. Un cambio de usuario no transfiere la caja.

**Si se aprueba PIN**, definir alta, restablecimiento, almacenamiento seguro, límites de intentos, revocación y auditoría en servidor. No guardar secretos en el navegador. Evaluar nuevos contratos y persistencia solo tras esa decisión.

**Aceptación.** Bloquear y reanudar con la identidad correcta. Al cambiar de operador no filtrar datos, permisos ni borradores de otro usuario. Probar sesión vencida, cambio de sucursal, usuario suspendido y turno ajeno.

### E12

**Finanzas.** Partir de `caja/index.vue`, `reportes/index.vue`, ventas, pagos, devoluciones y gastos. Separar ventas, efectivo del cajón, QR, comisiones y liquidaciones pendientes. Acordar fuente de costes y fórmula de rentabilidad con el negocio. No confundir recargo con comisión ni tratar un coste desconocido como cero.

**Contrato y aceptación.** Si faltan liquidaciones, proponer registro vinculado y correcciones compensatorias, permiso y reportes por canal. Conciliar una jornada con efectivo, QR, mixto, devolución, gasto y comisión. Probar jornadas que cruzan medianoche y liquidaciones posteriores sin cambiar cierres históricos.

### E13

**Inicio gerencial.** Usar `inicio/index.vue`, reportes y ejemplos analytics/workspace de la plantilla. Mostrar solo indicadores autorizados con período, sucursal, fecha de actualización y acceso al detalle con filtros aplicados. Priorizar ventas, diferencias de caja, pendientes y alertas de stock según el rol. Evitar que gerencia añada pasos al inicio del cajero.

**Aceptación.** Comparar tarjeta y reporte con idénticos filtros. Diferenciar carga, cero, error y ausencia de permiso. Evaluar consulta agregada solo si los contratos actuales no bastan. No solicitar datos restringidos para ocultarlos después.

### E14

**Avisos útiles.** Reutilizar `src/components/notificaciones-api.vue`, `src/utils/notificaciones-api.ts` y alertas de inventario. Cada aviso debe indicar qué pasó, a qué afecta y dónde resolverlo. Agrupar por sucursal, tipo y objeto. Priorizar faltantes, revisión de tandas y pedidos demorados. Solicitar umbrales al negocio. Notificaciones externas y sonidos requieren configuración explícita.

**Aceptación.** Un evento repetido produce un aviso activo. Al atenderlo se actualiza su estado. Permiso denegado por navegador deja alternativa en pantalla. Ninguna alerta ejecuta cobros, pedidos o ajustes por sí sola. Si se necesita seguimiento compartido, proponer contrato de lectura y resolución.

### E15

**Cortes y recuperación.** Revisar `src/components/servicio-no-disponible.vue`, `src/api/request.ts`, `src/utils/idempotencia.ts` y estados de cobro incierto. Distinguir desconexión previa al envío, pérdida de respuesta y fallo de actualización tras éxito. Conservar contexto autorizado y ofrecer consulta del resultado antes de repetir. Reintentar el mismo contenido con su misma clave.

**Aceptación.** Probar corte antes, durante y después del cobro y reapertura en otra sucursal. No afirmar éxito sin evidencia ni volver a cobrar por error de impresión o recarga. Si no existe consulta suficiente, proponer reconciliación autorizada por operación. La venta sin conexión requiere diseño y aprobación independientes sobre conflictos, stock, datos locales y cierres.

### E16

**Auditoría de salida.** Repetir los casos de E00 por perfil y dispositivo. Comparar resultados, revisar tareas que aún obligan a navegar, eliminar controles duplicados solo si su función queda cubierta y documentar por qué permanecen las revisiones esenciales. Distinguir capacidades comprobadas, ausentes y aplazadas. No declarar paridad con módulos externos no observados.

**Aceptación.** Cada caso termina con resultado reconocible, siguiente acción clara y recuperación ante error. Entregar evidencia de usuario, incidencias priorizadas, plan de despliegue gradual y recuperación compatible con datos ya confirmados. Sin despliegue automático.

## Controles comunes para aceptar una etapa

- **Autorización.** Comprobar en servidor permiso efectivo, sucursal y responsable cuando aplique. Probar permiso denegado y origen ajeno. Al cambiar contexto no mostrar respuestas tardías del anterior.
- **Consistencia.** Dinero y cantidades en servidor con BigDecimal según el plan. Mantener historia inmutable, movimientos vinculados, reservas y vencimientos. Para escrituras confirmadas exigir Idempotency-Key. Cubrir doble toque, dos terminales, clave repetida con otro contenido y fallo intermedio. Identificar qué evita duplicados.
- **Contrato.** Reutilizar API disponible. Para cambios aprobados actualizar `backend/openapi/openapi.yaml`, tipos, controlador, servicio y pruebas. Usar errores de problema HTTP existentes. Migraciones solo nuevas. No alterar datos reales para una demostración.
- **Interfaz.** Probar 390, 768 y 1366 px, altura reducida, teclado, táctil, foco, zoom, modo oscuro y cambio de paleta. Revisar carga, vacío, error, nombres largos, repetición y reanudación. No perder filtros ni ocultar acciones esenciales.
- **Evidencia.** Añadir pruebas de lógica nueva y transiciones afectadas. Usar la [matriz de cierre](../../.agents/skills/restaurante-feature-integral/references/cierre.md). No confundir lectura de código con ejecución.

## Para que lo ejecutes tú

AGY debe entregar al usuario solo los comandos aplicables al bloque y los archivos a revisar. El usuario decide cuándo ejecutarlos. Usar entorno de pruebas aislado para operaciones con efectos.

```bash
# Desde la raíz del repositorio
git diff --check
./backend/mvnw -o -q -f backend/pom.xml -DskipTests compile
./backend/mvnw -f backend/pom.xml test
./backend/mvnw -f backend/pom.xml spring-boot:run

# Desde frontend/ en otra terminal
pnpm --filter @vben/web-antd typecheck
pnpm exec vitest run --dom apps/web-antd/src
pnpm lint
pnpm build:antd
pnpm dev:antd
```

## Registro de continuidad

Copiar esta ficha por entrega. Si se interrumpe una etapa, dejar el siguiente paso concreto y conservar su casilla abierta.

| Campo | Registro inicial |
| --- | --- |
| Etapa / estado | E00 · pendiente de levantar recorridos |
| Evidencia disponible | Lectura parcial de Ventas, Caja, Inventario, guías y plantilla. Sin mediciones de operadores |
| Cambio autorizado | Documento de planificación |
| Tareas y mediciones | Registrar antes y después por caso, rol, dispositivo y escenario |
| Componentes y contratos | Anotar reutilizados, extraídos, nuevos y justificación |
| Verificación | Separar revisión de código, pruebas pendientes y resultados aportados por el usuario |
| Decisiones pendientes | Registrar solo las que bloquean la entrega actual |
| Próxima acción | Examinar apertura desde Ventas y venta habitual. Presentar propuesta acotada al usuario |

### Registro · E00 completada / E01 implementada (pendiente de verificación)

| Campo | Registro |
| --- | --- |
| Etapa / estado | E00 · completada / E01 · implementada, pendiente de verificación por el usuario |
| Evidencia disponible | Lectura de vistas (`inicio`, `ventas`, `caja`, `inventario`, `reportes`), router/guard, controladores (`Caja`, `Cocina`, `Venta`) y `openapi.yaml`. Sin mediciones en navegador ni ejecución de pruebas (delegadas al usuario) |
| Cambio autorizado | Cierre de E00 e implementación de E01 (entrada por perfil y ruta independiente de Cocina) |
| Tareas y mediciones | Inventario E00 levantado sobre 8 casos base y brechas E01–E16; pendiente medición manual de tiempos y flujos por perfil |
| Componentes y contratos | Reutilizados `CocinaViva.vue`, `DialogoVentas.vue`, `EncabezadoOperacion.vue`; nueva vista `views/restaurante/cocina/index.vue`, utilidad `utils/inicio-perfil.ts` y pruebas `utils/__tests__/inicio-perfil.test.ts`. Sin cambios de backend ni OpenAPI |
| Verificación | Revisión estática de código realizada. Pendiente por el usuario: `typecheck`, `vitest`, `lint` y prueba manual en navegador por perfil (sin acceso, cajero, cocinero, almacenero, gerencia, enlaces directos y cambio de sucursal) |
| Decisiones pendientes | Para E03: `GET /api/v1/caja/sucursales/{idSucursal}/turno` exige `gastos.consultar` en `CajaService`; definir si un cajero sin `gastos.consultar` debe poder consultar estado del turno desde Ventas |
| Próxima acción | Tras verificar E01, presentar propuesta acotada de E02/E03 (conservar filtros de carta en Ventas e integrar apertura de caja y gastos sin abandonar Ventas) |

### Registro · Bloque E02, E03, E04, E05, E09, E13 y E15 implementado (pendiente de verificación)

| Campo | Registro |
| --- | --- |
| Etapa / estado | E01–E05, E09, E13 y E15 · implementadas en código, pendientes de compilación, pruebas y validación en navegador por el usuario |
| Evidencia disponible | Revisión estática de todos los archivos modificados. Sin ejecución de `typecheck`, `vitest`, `lint`, `mvnw` ni navegador (delegadas al usuario según `AGENTS.md` §6) |
| Cambio autorizado | Implementación de corrido del bloque aprobado: E02 (filtros persistentes y resolución de reserva), E03 (turno/apertura/gasto en Ventas, arqueo y motivo en historial de Caja, permiso ampliado en `CajaService.turno`), E04 (proyección de carrito y agotados desde carta), E05 (acciones contextuales desde Alertas de inventario), E09 (diferenciación de comprobante interno vs reserva), E13 (indicadores gerenciales autorizados en Inicio) y E15 (idempotencia en devoluciones y mensajes de cobro incierto) |
| Tareas y mediciones | Pendiente medición real de los 8 casos base y verificación en 390/768/1366 px |
| Componentes y contratos | Extraídos `caja/DialogoAbrirCaja.vue` y `caja/DialogoRegistrarGasto.vue`; nueva función `existenciasConCarrito` en `utils/cocina.ts` y pruebas en `utils/__tests__/proyeccion-carrito.test.ts`; `CajaService.turno` acepta `gastos.consultar`, `caja.abrir`, `caja.cerrar` o `ventas.cobrar` (sin migración ni cambio de ruta). Intactos `pantalla-pedidos/` (E08) y `avisos-operativos/` (E14) |
| Verificación | Pendiente por el usuario: `git diff --check`, compilación/pruebas Maven en `CajaService`, `typecheck`, `vitest`, `lint` y recorrido manual en navegador |
| Decisiones pendientes | E06 (canales/recargos/comisiones), E07 (SSE si el polling de 15 s no basta), E10 (pregunta 12 / I05), E11 (política de terminal compartida/PIN), E12 (costes/rentabilidad/liquidaciones) |
| Próxima acción | Ejecutar verificaciones locales, marcar casillas validadas y definir reglas de negocio para E06/E10/E11/E12 o integrar E08/E14 |

### Registro · E07 (SSE en tiempo real) implementada y casillas E01–E05, E09, E13, E15 cerradas

| Campo | Registro |
| --- | --- |
| Etapa / estado | E00–E05, E09, E13, E15 · cerradas `[x]` por indicación del usuario / E07 (SSE) · implementada, pendiente de verificación |
| Evidencia disponible | Revisión estática de backend (`CocinaEventosService`, `CocinaController`, `CocinaService`, `CajaService`), `openapi.yaml` y frontend (`cocina-eventos.ts`, `ventas/index.vue`, `cocina/index.vue`, `CocinaViva.vue`). Sin compilación ni ejecución de pruebas por el agente |
| Cambio autorizado | Cierre de casillas implementadas e implementación de E07 (tiempo real SSE autenticado por sucursal sin token en URL) |
| Tareas y mediciones | Pendiente verificar reconexión, cambio de sucursal y sincronización entre dos ventanas/puestos |
| Componentes y contratos | Nuevo `GET /api/v1/cocina/sucursales/{idSucursal}/eventos` (`text/event-stream`, permiso `cocina.consultar`) documentado en `openapi.yaml`; cliente `api/restaurante/cocina-eventos.ts` con `fetch` + `Authorization: Bearer` y pruebas `cocina-eventos.test.ts`; barra manual de `CocinaViva.vue` oculta mientras SSE está en vivo |
| Verificación | Pendiente por el usuario: compilación/pruebas Maven, `typecheck`, `vitest`, `lint` y prueba en dos pestañas/puestos |
| Decisiones pendientes | E06 (canales/recargos), E10 (pregunta 12 / I05), E11 (terminal compartida/PIN), E12 (costes/rentabilidad); E08 y E14 tienen carpetas locales sin integrar |
| Próxima acción | Probar SSE en dos puestos y confirmar si se definen reglas de E06/E11/E12 o se integran E08/E14 |
