# Sazón · Entrega de componentes para AGY

**Estado** · Componentes aislados, sin rutas, sin datos simulados en producción y sin solicitudes de red. Lectura de código realizada. Compilación, pruebas y verificación visual pendientes. Mantener abiertas E08, E09 y E14 del [plan maestro](PLAN-MAESTRO.md). Esta entrega no altera E00 ni el recorrido de caja actual.

Todas las rutas de código parten de `frontend/apps/web-antd/src/`. Los ejemplos son fragmentos para los contenedores que AGY integre después de acordar cada bloque conforme a [AGENTS.md](../../AGENTS.md). Los nombres de variables ilustran el enlace con el contenedor. Los tipos locales de presentación no imponen contratos de API.

## E08 · Pantalla de retiro

**Dependencia E07.** Crear una vista contenedora para el dispositivo autorizado, independiente de la sesión del cajero. Importar `PantallaPedidos` de `#/views/restaurante/pantalla-pedidos/index.vue` y `PanelRetiro` de `./pedidos.ts` en esa carpeta.

```vue
<PantallaPedidos
  :estado="estadoConexion"
  :id-sucursal="sucursalAutorizada"
  :sucursal="nombrePublico"
  :panel="panelVigente"
/>
```

- El dispositivo necesita una proyección mínima autorizada en servidor. Nunca cargar el estado interno completo de cocina en una pantalla de clientes. Excluir datos personales, identificadores internos de venta, importes, reservas sin pagar y acciones de gestión.
- Estado local `cargando | conectado | desconectado`. Entregar `null` durante cambios de contexto y una foto completa `{ idSucursal, ordenes: [{ numero, estado }] }` al recibir datos vigentes. El número es un entero positivo único por jornada y sucursal. Estados de presentación `PREPARANDO` y `LISTO`. Acordar mapeo con E07 y confirmar unicidad. Si el negocio reutiliza números simultáneamente, resolver antes de activar.
- Mantener el orden recibido. Al entregar, quitar la orden de la siguiente foto. Ante pérdida de vigencia, marcar desconectado. Al cambiar de jornada o dispositivo, remontar con una nueva clave y descartar respuestas viejas. El contenedor decide cuándo caducan los datos y cómo reconectar.
- Se muestran seis números por columna y se rota cada ocho segundos cuando hace falta. Son valores iniciales de interfaz. Hay pausa, avance manual y pantalla completa bajo acción del operador. Probar distancia, números largos, orientación, navegación por teclado, tema y lectores de pantalla con el equipo real.

## E09 · Comprobantes, reservas y comandas

**Dependencias E03 y E07.** Usar `#/components/impresion/VistaImpresion.vue` con los tipos de `ticket.ts`. En `ventas/index.vue` revisar `verFicha`, `imprimir`, el diálogo actual y la impresión global de `#ficha-cliente`. Al migrar, dejar una sola acción Imprimir en el diálogo y una sola vía de impresión. Conservar accesos desde última venta e historial. No montar dos diálogos.

```vue
<VistaImpresion
  v-if="fichaAutorizada"
  :documento="{ tipo: 'comprobante', texto: fichaAutorizada }"
  :ancho-inicial="80"
/>
```

| Documento | Origen y tratamiento |
| --- | --- |
| comprobante | Usar el texto exacto de `ventas.comprobanteVenta(idSucursal, idVenta)`. El servidor genera el comprobante interno con totales y pagos. |
| reserva | Usar `fichaReserva(lineas)` de `utils/cocina.ts` solo con líneas válidas. Conservar la indicación de pago pendiente. |
| comanda | Proveer `{ tipo: 'comanda', orden, lineas: [{ cantidad, descripcion, observacion? }] }` desde el despacho autorizado. No inferir precios, recetas o instrucciones. |

El selector admite 58 y 80 mm. El navegador abre su diálogo sobre un documento aislado de texto. El operador debe elegir el rollo correcto en el controlador. No hay impresión silenciosa ni indicación de éxito físico. Cancelar no altera la venta. Probar reintento, reimpresión, líneas largas, acentos y ajuste a ancho real. Si la política del navegador o del equipo impide imprimir, conservar la vista previa. Desmontar al cerrar o cambiar de usuario, sucursal o registro.

## E14 · Avisos operativos

**Dependencias E05 y E07.** Importar `#/components/avisos-operativos/AvisosOperativos.vue` en el puesto pertinente. Mantener `components/notificaciones-api.vue` para respuestas de API. No repetir el mismo hecho en ambos canales.

```vue
<AvisosOperativos
  :id-sucursal="sesion.idSucursal"
  :avisos="avisosActivos"
  :vigente="datosActualizados"
  @atender="abrirAccionAutorizada"
/>
```

- Entregar la lista completa de avisos activos y autorizados. Ver `AvisoOperativo` en `avisos.ts`. Clave por sucursal, tipo y objeto. La versión numérica mayor prevalece dentro de cada lista. El origen debe descartar respuestas atrasadas y retirar avisos resueltos. Prioridades `alta`, `media` y `normal`. Confirmar umbrales con el negocio.
- `accion` es una etiqueta opcional. Omitirla sin permiso. Al recibir `atender`, validar contexto y abrir la ficha correspondiente sin perder el carrito. No ejecutar una escritura por el mero hecho de abrir el aviso. El servidor sigue validando permisos y sucursal.
- Al desconectar, establecer `vigente=false`. Al reconectar, enviar la lista completa. El sonido es local, voluntario y se activa con un tono de muestra. Se emite un tono por lote con altas nuevas, no por cada consulta. La primera carga, el cambio de orden y la primera lista tras reconectar permanecen en silencio. Se desactiva al desmontar o desactivar la vista. No requiere permisos de notificaciones del sistema.
- Montar un único emisor por puesto para un mismo hecho. Confirmar con el operador si quiere persistir preferencias de audio o recibir avisos con la pestaña oculta. Estas opciones no están activas.

## Para que lo ejecutes tú

Desde la raíz, en una terminal del usuario. Los componentes aún no aparecen en el menú. Para la revisión visual, primero integrarlos en sus contenedores autorizados.

```bash
git diff --check
cd frontend
pnpm --filter @vben/web-antd typecheck
pnpm exec vitest run --dom apps/web-antd/src/views/restaurante/pantalla-pedidos apps/web-antd/src/components/impresion apps/web-antd/src/components/avisos-operativos
pnpm lint
pnpm build:antd
pnpm dev:antd
```

Revisar `pedidos.test.ts`, `pantalla.test.ts`, `ticket.test.ts` y `avisos.test.ts`. La impresión física, el audio, la reconexión real y el aislamiento en servidor requieren validación posterior. Anotar en el plan maestro resultados, limitaciones y siguiente paso cuando se integre cada bloque.
