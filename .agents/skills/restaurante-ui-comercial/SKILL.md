---
name: restaurante-ui-comercial
description: Rediseñar interfaces del sistema Sazón en Vue 3, Vben y Ant Design Vue con identidad gastronómica comercial. Usar para propuestas visuales, prototipos y cambios de UI del POS, login, inicio, cocina, caja e inventario de Sazón. Excluir tareas exclusivamente de backend o contabilidad.
---

# Diseño comercial de Sazón

Identifica quién usa la pantalla, qué decisión toma y qué necesita ver mientras trabaja. Diseña para esa tarea. En caja, por ejemplo, el operador debe localizar un plato, reconocer su variante y ver el total sin perder el pedido.

## Alcance

- Ubica el proyecto (habitualmente ~/IdeaProjects/restaurante). Lee AGENTS.md y la skill local restaurante-frontend-vben. Respeta las reglas vigentes de aprobación y verificación. Para propuestas, entrega la composición y los estados sin editar el proyecto. Para implementación, presenta el plan que exige el repositorio antes de modificarlo.
- Trabaja en frontend/apps/web-antd/src. Sigue las rutas reales y revisa los componentes antes de cambiar la composición. Conserva eventos, validaciones, atajos, permisos por sucursal, estados de carga y prevención de cobros duplicados.
- Separa las mejoras visuales de las nuevas capacidades de negocio. Usa datos existentes. Marca cualquier dato de ejemplo en prototipos y mantenlo fuera de producción.

## Dirección visual

Usa el estilo de una carta de pollería contemporánea. Da protagonismo a los platos en ventas y a la información operativa en gestión. Reutiliza la marca y los recursos autorizados del restaurante. Si falta una foto, usa el icono de categoría sobre fondo cálido. Evita repetir una misma foto en productos distintos.

Como punto de partida, define variables CSS en el contenedor de la experiencia. Integra los colores con el tema existente y ajusta equivalentes para modo oscuro. Evita reglas globales que alteren otros módulos.

- Fondo crema #FAF8F5, superficie blanca, texto carbón #1C1917, secundario #625750.
- Acción principal terracota #B83B0C con texto blanco. Usa naranja #F97316 con texto oscuro para resaltar la selección. Reserva rojo para errores o acciones destructivas.
- Usa la fuente disponible, cifras tabulares para dinero, precios seminegrita y títulos breves. Prueba títulos de 24–32 px y controles de 16 px. Espaciado en múltiplos de 4 px, radios de 12–16 px y sombras discretas.
- Mantén una acción dominante por contexto. Evita degradados decorativos, tarjetas anidadas y banners que desplacen el contenido de trabajo. Usa iconos de la librería existente con etiquetas claras.
- Mantén objetivos táctiles de al menos 44 × 44 px, foco visible, navegación por teclado y contraste de 4.5 a 1 para texto normal. Combina color con texto para cada estado. Respeta movimiento reducido.

## Composición según la pantalla

**Ventas** — Revisa views/restaurante/ventas/index.vue y CartaVenta.vue. Encabezado compacto con sucursal, turno y canal. Búsqueda y categorías accesibles al desplazarse. Rejilla adaptable con fotos recortadas en proporción consistente, nombres completos, precio y disponibilidad por variante. Distingue listas, en espera, agotadas y disponibilidad desactualizada. Conserva el acceso inmediato a variantes frecuentes. En escritorio reserva unos 340–400 px al pedido, con líneas desplazables y total y cobro siempre visibles. En móvil muestra una barra inferior con cantidad y total que abra el pedido sin perder filtros ni posición. Evita cubrir el último producto. No presentes el saldo actual como proyección del carrito.

**Acceso** — Revisa layouts/auth.vue y views/_core/authentication/login.vue. En escritorio combina una foto gastronómica y un formulario compacto. En móvil prioriza los campos y el botón con el teclado abierto. Conserva AuthenticationLogin, gestión de errores y configuración inicial cuando corresponda.

**Inicio** — Revisa views/restaurante/inicio/index.vue. Destaca la sucursal activa y el acceso más frecuente según permisos. Agrupa tareas secundarias por operación. Solo muestra indicadores de negocio disponibles y autorizados. Distingue datos pendientes de un valor cero.

**Cocina** — En ventas/CocinaViva.vue prioriza número de pedido, tiempo, piezas, estado y siguiente acción. Diferencia producción por tandas de pedidos pendientes. Mantén visibles las alertas de revisión y los tamaños sin confirmar. Evita que una actualización desplace el control que se está pulsando.

**Caja, reportes e inventario** — Conserva tablas cuando ayuden a comparar cifras. Alinea importes, fija encabezados en listas largas y agrupa filtros secundarios. Separa visualmente cobros, devoluciones y cierres. Mantén confirmaciones y motivos de corrección.

## Entrega

Explica qué acción se simplifica y qué comportamiento se conserva. Revisa según las reglas del proyecto o entrega una guía de revisión manual para 390, 768 y 1366 px. Incluye nombres largos, foto ausente, pedido vacío y extenso, agotados, error de red, teclado y permisos restringidos. Indica qué se observó realmente y qué queda sin comprobar.
