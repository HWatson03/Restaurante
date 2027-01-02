<script lang="ts" setup>
import type { WorkbenchProjectItem } from '@vben/common-ui';
import type { TableColumnsType } from 'ant-design-vue';

import { computed, nextTick, onMounted, reactive, ref, watch } from 'vue';

import { WorkbenchProject } from '@vben/common-ui';
import { IconifyIcon } from '@vben/icons';

import {
  Alert,
  Button,
  Card,
  Input,
  InputNumber,
  message,
  Modal,
  Popconfirm,
  Segmented,
  Select,
  Space,
  Table,
  Tag,
} from 'ant-design-vue';

import * as api from '#/api/restaurante/catalogo';
import * as inv from '#/api/restaurante/inventario';
import EncabezadoOperacion from '#/components/encabezado-operacion.vue';
import { useSesionStore } from '#/store/sesion';
import { iconoProducto } from '#/utils/iconos-producto';
import { nuevaClaveIdempotencia } from '#/utils/idempotencia';
import { notificarExito } from '#/utils/notificaciones-api';
import { paginasSiguientes } from '#/utils/paginacion';
import { usePestanaActiva } from '#/utils/pestana-activa';
import {
  ejecutar,
  etiquetaEstado,
  formatearCantidad,
  formatearFechaHora,
  intentar,
  requerir,
} from '#/utils/restaurante';

import SelectorIconoProducto from '../catalogo/SelectorIconoProducto.vue';

import Recepciones from './Recepciones.vue';

defineOptions({ name: 'Inventario' });

const pestanaActiva = usePestanaActiva();
watch(pestanaActiva, (activa) => {
  if (activa) void cargarArticulos();
});

const sesion = useSesionStore();
const unidades = ref<api.Unidad[]>([]);
const puedeEntradas = computed(() => sesion.tiene('inventario.entradas'));
const puedeMermas = computed(() => sesion.tiene('inventario.mermas'));
const puedeAjustes = computed(() => sesion.tiene('inventario.ajustes'));
const puedeConteos = computed(() => sesion.tiene('inventario.conteos'));
const puedeEditarIcono = computed(() => sesion.tiene('menu.editar'));

type Seccion = 'alertas' | 'conteos' | 'recepciones' | 'stock';
const seccion = ref<Seccion>('stock');
const SECCIONES: { icon: string; label: string; value: Seccion }[] = [
  { icon: 'lucide:boxes', label: 'Stock y movimientos', value: 'stock' },
  { icon: 'lucide:truck', label: 'Recepciones', value: 'recepciones' },
  { icon: 'lucide:triangle-alert', label: 'Alertas', value: 'alertas' },
  { icon: 'lucide:clipboard-check', label: 'Conteo físico', value: 'conteos' },
];
const vistaRecepciones = ref<InstanceType<typeof Recepciones>>();

async function abrirRecepcion() {
  seccion.value = 'recepciones';
  await nextTick();
  vistaRecepciones.value?.abrir();
}

/* ---------- Artículos controlados (con unidad base) ---------- */

const articulos = ref<api.Producto[]>([]);

function incorporarInsumo(producto: api.Producto) {
  if (producto.idSucursal !== sesion.idSucursal) return;
  articulos.value = [...articulos.value.filter((actual) => actual.idProducto !== producto.idProducto), producto];
}

const idProducto = ref<number | undefined>(undefined);
const busquedaArticulos = ref('');
const cargandoArticulos = ref(false);
const errorArticulos = ref(false);

function normalizarBusqueda(texto: string) {
  return texto.normalize('NFD').replaceAll(/[\u0300-\u036f]/g, '').toLocaleLowerCase('es').trim();
}

function unidadArticulo(articulo: api.Producto) {
  return unidades.value.find((unidad) => unidad.idUnidadMedida === articulo.idUnidadBase)?.simbolo ?? 'unidad base';
}

const articulosFiltrados = computed(() => {
  const terminos = normalizarBusqueda(busquedaArticulos.value).split(/\s+/).filter(Boolean);
  return articulos.value.filter((articulo) => {
    const texto = normalizarBusqueda(`${articulo.nombre} ${articulo.tipo === 'INSUMO' ? 'Insumo' : 'Producto'} ${unidadArticulo(articulo)}`);
    return terminos.every((termino) => texto.includes(termino));
  });
});

const tarjetasArticulos = computed<WorkbenchProjectItem[]>(() =>
  articulosFiltrados.value.map((articulo) => ({
    color: 'hsl(var(--primary))',
    content: unidadArticulo(articulo),
    date: '',
    group: articulo.tipo === 'INSUMO' ? 'Insumo' : 'Producto',
    icon: iconoProducto(articulo.icono),
    title: articulo.nombre,
    url: String(articulo.idProducto),
  })),
);

function seleccionarTarjeta(item: WorkbenchProjectItem, evento: MouseEvent) {
  const articulo = articulos.value.find((actual) => String(actual.idProducto) === item.url);
  if (articulo) void seleccionarArticulo(articulo, evento);
}

const articuloIcono = ref<api.Producto | null>(null);
const iconoElegido = ref<null | string>(null);
const guardandoIcono = ref(false);
const confirmarDescarteIcono = ref(false);
const errorIcono = ref('');
let disparadorIcono: HTMLElement | undefined;
let iconoGuardado = false;

function abrirEditorIcono(item: WorkbenchProjectItem, evento: MouseEvent) {
  if (!puedeEditarIcono.value || guardandoIcono.value || enviando.value || modalAbierto.value) return;
  const articulo = articulos.value.find((actual) => String(actual.idProducto) === item.url);
  if (!articulo) return;
  disparadorIcono = evento.currentTarget instanceof HTMLElement ? evento.currentTarget : undefined;
  articuloIcono.value = articulo;
  iconoElegido.value = articulo.icono ?? null;
  confirmarDescarteIcono.value = false;
  errorIcono.value = '';
  iconoGuardado = false;
  enfocarSelectorIcono();
}

function enfocarSelectorIcono() {
  void nextTick(() => {
    const control = document.querySelector<HTMLButtonElement>('#formulario-icono-inventario button[aria-pressed="true"]') ??
      document.querySelector<HTMLInputElement>('#formulario-icono-inventario input[aria-label="Buscar icono"]');
    control?.focus({ preventScroll: true });
  });
}

function seguirEligiendoIcono() {
  confirmarDescarteIcono.value = false;
  enfocarSelectorIcono();
}

function cerrarEditorIcono() {
  if (guardandoIcono.value) return;
  if (iconoElegido.value !== (articuloIcono.value?.icono ?? null)) {
    confirmarDescarteIcono.value = true;
    void nextTick(() => document.getElementById('seguir-eligiendo-icono')?.focus());
  } else {
    articuloIcono.value = null;
  }
}

function alCerrarEditorIcono() {
  if (articuloIcono.value || !pestanaActiva.value || seccion.value !== 'stock') return;
  if (disparadorIcono?.isConnected) disparadorIcono.focus({ preventScroll: true });
  if (iconoGuardado) mostrarConfirmacion('Icono actualizado');
  iconoGuardado = false;
}

async function guardarIcono() {
  const articulo = articuloIcono.value;
  const sucursal = sesion.idSucursal;
  if (!articulo || sucursal === null || articulo.idSucursal !== sucursal ||
      !puedeEditarIcono.value || guardandoIcono.value || confirmarDescarteIcono.value) return;
  const icono = iconoElegido.value;
  guardandoIcono.value = true;
  errorIcono.value = '';
  const guardado = await intentar(async () => {
    await api.cambiarIconoProducto(articulo.idProducto, sucursal, icono);
    return true;
  });
  guardandoIcono.value = false;
  if (sesion.idSucursal !== sucursal || articuloIcono.value?.idProducto !== articulo.idProducto) return;
  if (!guardado) {
    errorIcono.value = 'No se pudo guardar el icono. Conservamos tu selección para que reintentes.';
    return;
  }
  articulos.value = articulos.value.map((actual) => actual.idProducto === articulo.idProducto ? { ...actual, icono } : actual);
  iconoGuardado = true;
  articuloIcono.value = null;
}

async function seleccionarArticulo(articulo: api.Producto, evento: MouseEvent) {
  if (enviando.value || modalAbierto.value || articuloIcono.value) return;
  const disparador = evento.currentTarget;
  const sucursal = sesion.idSucursal;
  if (idProducto.value === articulo.idProducto) void cargarStock();
  idProducto.value = articulo.idProducto;
  await nextTick();
  if (sesion.idSucursal !== sucursal || idProducto.value !== articulo.idProducto || !pestanaActiva.value) return;
  abrirGestionInventario();
  if (disparador instanceof HTMLElement) disparadorModal = disparador;
}

async function todosLosProductos(sucursal: number): Promise<api.Producto[]> {
  const todos: api.Producto[] = [];
  const primera = await api.listarProductos({
    idSucursal: sucursal,
    pagina: 0,
    tamano: 100,
  });
  if (!primera) return todos;
  todos.push(...primera.contenido);
  for (const pagina of paginasSiguientes(
    primera.pagina,
    primera.totalPaginas,
  )) {
    const res = await api.listarProductos({
      idSucursal: sucursal,
      pagina,
      tamano: 100,
    });
    if (!res) break;
    todos.push(...res.contenido);
    if (res.ultima) break;
  }
  return todos;
}

async function cargarArticulos() {
  if (sesion.idSucursal === null) return;
  const sucursal = sesion.idSucursal;
  cargandoArticulos.value = true;
  errorArticulos.value = false;
  const [todos, medidas] = await Promise.all([
    intentar(() => todosLosProductos(sucursal)),
    intentar(() => api.listarUnidades(sucursal)),
  ]);
  if (sesion.idSucursal === sucursal) unidades.value = medidas ?? [];
  if (sesion.idSucursal !== sucursal) return;
  cargandoArticulos.value = false;
  errorArticulos.value = !todos;
  articulos.value = (todos ?? []).filter(
    (p) =>
      (p.tipo === 'INSUMO' || p.tipo === 'PRODUCTO') &&
      p.idUnidadBase !== null &&
      !p.archivado,
  );
}

const articuloSel = computed(() =>
  articulos.value.find((a) => a.idProducto === idProducto.value),
);

const unidadSel = computed(() =>
  unidades.value.find(
    (u) => u.idUnidadMedida === articuloSel.value?.idUnidadBase,
  ),
);
const etiquetaUnidad = computed(
  () => unidadSel.value?.simbolo ?? 'unidad base',
);

/* ---------- Saldo y movimientos ---------- */

const saldo = ref<inv.Saldo | null>(null);
const movimientos = ref<inv.Movimiento[]>([]);
const cargandoStock = ref(false);

let versionStock = 0;
const errorStock = ref(false);
async function cargarStock() {
  const version = ++versionStock;
  const sucursal = sesion.idSucursal;
  const producto = idProducto.value;
  saldo.value = null;
  movimientos.value = [];
  errorStock.value = false;
  if (sucursal === null || producto === undefined) {
    cargandoStock.value = false;
    return;
  }
  cargandoStock.value = true;
  const [s, m] = await Promise.all([
    intentar(() => inv.obtenerSaldo(sucursal, producto)),
    intentar(() => inv.listarMovimientos(sucursal, producto)),
  ]);
  if (version !== versionStock || sesion.idSucursal !== sucursal) return;
  saldo.value = s ?? null;
  movimientos.value = m ?? [];
  errorStock.value = !s || !m;
  cargandoStock.value = false;
}

watch(idProducto, () => {
  modalAbierto.value = false;
  confirmarDescarte.value = false;
  operacionPendiente.value = null;
  confirmacionPendiente = undefined;
  operacion.value = null;
  limpiarOperacion();
  errorMinimo.value = '';
  minimo.value = null;
  minimoGuardado.value = null;
  soloMermas.value = false;
  paginaMovimientos.value = 1;
  void cargarStock();
});
watch(
  () => sesion.idSucursal,
  () => {
    idProducto.value = undefined;
    articuloIcono.value = null;
    iconoGuardado = false;
    busquedaArticulos.value = '';
    articulos.value = [];
    unidades.value = [];
    alertas.value = [];
    void cargarStock();
    void cargarArticulos();
    void cargarAlertas();
  },
);

const soloMermas = ref(false);
const paginaMovimientos = ref(1);
const mermas = computed(() =>
  movimientos.value.filter((m) => m.tipo === 'MERMA'),
);
const movimientosVisibles = computed(() =>
  soloMermas.value ? mermas.value : movimientos.value,
);
watch(soloMermas, () => {
  paginaMovimientos.value = 1;
});

const columnasMovimientos: TableColumnsType<inv.Movimiento> = [
  { key: 'fecha', title: 'Fecha', width: 170 },
  { dataIndex: 'tipo', key: 'tipo', title: 'Tipo', width: 160 },
  { align: 'right', key: 'cantidad', title: 'Cantidad', width: 120 },
  { dataIndex: 'referencia', key: 'referencia', title: 'Referencia' },
  { dataIndex: 'motivo', key: 'motivo', title: 'Motivo' },
  { key: 'acciones', title: '', width: 110 },
];

/* ---------- Operaciones ---------- */

type Operacion = 'ajuste' | 'entrada' | 'merma' | 'stockMinimo';
const operacion = ref<null | Operacion>(null);
const guardando = ref(false);
const modalAbierto = ref(false);
const confirmarDescarte = ref(false);
const operacionPendiente = ref<null | Operacion>(null);
const cuerpoModal = ref<HTMLElement>();
let disparadorModal: HTMLElement | undefined;
let confirmacionPendiente: string | undefined;
const minimo = ref<null | number>(null);
const minimoGuardado = ref<null | number>(null);
const guardandoMinimo = ref(false);
const erroresOperacion = reactive({ cantidad: '', motivo: '', referencia: '' });
const errorMinimo = ref('');
const form = reactive({
  cantidad: null as null | number,
  codigoLote: '',
  fechaVencimiento: '',
  incrementar: true,
  motivo: '',
  referencia: '',
});
let intentoMovimiento: undefined | { clave: string; contenido: string };
const TITULO_OPERACION: Record<Operacion, string> = {
  ajuste: 'Ajustar existencias',
  entrada: 'Registrar entrada',
  merma: 'Registrar merma',
  stockMinimo: 'Guardar mínimo',
};
const AYUDA_OPERACION: Record<Operacion, { titulo: string; descripcion: string; ejemplo: string }> = {
  entrada: {
    titulo: 'Entrada · recibiste más existencias',
    descripcion: 'Úsala cuando ingresen unidades de este artículo, por ejemplo, una entrega de un proveedor. Escribe cuánto recibiste: esa cantidad se sumará al inventario. Para recibir varios artículos juntos, utiliza Recepciones.',
    ejemplo: 'Ejemplo: tienes 45 botellas y recibes 10 más. Registra una entrada de 10; no escribas 55.',
  },
  merma: {
    titulo: 'Merma · se perdió parte del inventario',
    descripcion: 'Úsala para registrar artículos dañados, derrames u otras pérdidas. Escribe la cantidad que se perdió y explica la causa; esa cantidad se descontará del disponible.',
    ejemplo: 'Ejemplo: se rompen 2 botellas. Registra una merma de 2 y como motivo, «Botellas rotas».',
  },
  ajuste: {
    titulo: 'Ajuste de stock · corrige una diferencia',
    descripcion: 'Úsalo cuando las existencias reales no coincidan con el sistema y necesites corregir la diferencia. Elige sumar o restar y escribe solo esa diferencia, no el total contado. La corrección queda registrada en el historial.',
    ejemplo: 'Ejemplo: el sistema muestra 45 botellas, pero contaste 43. Elige «Restar existencias» y escribe 2. Para hacer una revisión mediante conteo, utiliza Conteo físico.',
  },
  stockMinimo: {
    titulo: 'Stock mínimo · define cuándo necesitas reponer',
    descripcion: 'Configura una alerta para este artículo en la sucursal actual. Aparecerá en Alertas cuando el stock disponible sea igual o inferior al mínimo. Guardarlo no suma ni resta existencias.',
    ejemplo: 'Ejemplo: si guardas un mínimo de 5, se mostrará una alerta cuando queden 5 unidades disponibles o menos.',
  },
};
const opcionesOperacion = computed(() => [
  ...(puedeEntradas.value ? [{ label: 'Entrada', value: 'entrada' }] : []),
  ...(puedeMermas.value ? [{ label: 'Merma', value: 'merma' }] : []),
  ...(puedeAjustes.value ? [{ label: 'Ajuste de stock', value: 'ajuste' }, { label: 'Stock mínimo', value: 'stockMinimo' }] : []),
]);
const enviando = computed(() => guardando.value || guardandoMinimo.value);
const hayCambios = computed(() => form.cantidad !== null || !!form.codigoLote || !!form.fechaVencimiento ||
  !form.incrementar || !!form.motivo || !!form.referencia || minimo.value !== null);

function enfocarCampoModal() {
  if (!modalAbierto.value || !pestanaActiva.value) return;
  void nextTick(() => document.getElementById(operacion.value === 'stockMinimo' ? 'cantidad-minima' : operacion.value ? 'cantidad-movimiento' : 'historial-movimientos-inventario')?.focus({ preventScroll: true }));
}
watch([cuerpoModal, pestanaActiva], enfocarCampoModal);
function abrirGestionInventario() {
  if (!articuloSel.value || enviando.value) return;
  disparadorModal = document.activeElement instanceof HTMLElement ? document.activeElement : undefined;
  confirmarDescarte.value = false;
  operacionPendiente.value = null;
  if (!opcionesOperacion.value.some((opcion) => opcion.value === operacion.value)) {
    operacion.value = (opcionesOperacion.value[0]?.value as Operacion | undefined) ?? null;
  }
  modalAbierto.value = true;
  enfocarCampoModal();
}
function solicitarCierreModal() {
  if (enviando.value) return;
  operacionPendiente.value = null;
  if (hayCambios.value) {
    confirmarDescarte.value = true;
    void nextTick(() => document.getElementById('seguir-editando-inventario')?.focus());
    return;
  }
  modalAbierto.value = false;
}
function descartarCambiosModal() {
  if (enviando.value) return;
  const destino = operacionPendiente.value;
  limpiarOperacion();
  minimo.value = null;
  errorMinimo.value = '';
  confirmarDescarte.value = false;
  operacionPendiente.value = null;
  if (destino) {
    operacion.value = destino;
    enfocarCampoModal();
  } else {
    modalAbierto.value = false;
  }
}
function seguirEditandoModal() {
  confirmarDescarte.value = false;
  operacionPendiente.value = null;
  enfocarCampoModal();
}
function alCerrarModal() {
  if (modalAbierto.value) return;
  confirmarDescarte.value = false;
  const titulo = confirmacionPendiente;
  confirmacionPendiente = undefined;
  if (!pestanaActiva.value || seccion.value !== 'stock') return;
  if (disparadorModal?.isConnected) disparadorModal.focus({ preventScroll: true });
  if (titulo) mostrarConfirmacion(titulo);
}

function limpiarOperacion() {
  Object.assign(form, {
    cantidad: null,
    codigoLote: '',
    fechaVencimiento: '',
    incrementar: true,
    motivo: '',
    referencia: '',
  });
  Object.assign(erroresOperacion, { cantidad: '', motivo: '', referencia: '' });
  intentoMovimiento = undefined;
}
function abrirOperacion(valor: number | string) {
  if (
    enviando.value || confirmarDescarte.value || valor === operacion.value ||
    !opcionesOperacion.value.some((opcion) => opcion.value === valor)
  ) return;
  if (hayCambios.value) {
    operacionPendiente.value = valor as Operacion;
    confirmarDescarte.value = true;
    void nextTick(() => document.getElementById('seguir-editando-inventario')?.focus());
    return;
  }
  operacion.value = valor as Operacion;
  Object.assign(erroresOperacion, { cantidad: '', motivo: '', referencia: '' });
  errorMinimo.value = '';
  enfocarCampoModal();
}
function mostrarConfirmacion(titulo: string) {
  notificarExito(titulo, 'inventario-operacion');
}

function errorCantidad(valor: null | number, permiteCero = false) {
  if (
    valor === null ||
    !Number.isFinite(valor) ||
    (permiteCero ? valor < 0 : valor <= 0)
  )
    return permiteCero
      ? 'Indica una cantidad igual o mayor que cero.'
      : 'Indica una cantidad mayor que cero.';
  const escala = unidadSel.value?.escala ?? 6;
  const [coeficiente = '', exponente = '0'] = String(valor).split('e');
  const decimales = Math.max(
    0,
    (coeficiente.split('.')[1]?.length ?? 0) - Number(exponente),
  );
  return decimales > escala
    ? escala === 0
      ? 'Esta unidad requiere una cantidad entera.'
      : `Esta unidad admite hasta ${escala} decimales.`
    : '';
}
async function guardarMinimo() {
  if (
    guardandoMinimo.value ||
    !puedeAjustes.value ||
    sesion.idSucursal === null ||
    idProducto.value === undefined
  )
    return;
  errorMinimo.value = errorCantidad(minimo.value, true);
  if (errorMinimo.value) {
    document.getElementById('cantidad-minima')?.focus();
    return;
  }
  const sucursal = sesion.idSucursal;
  const producto = idProducto.value;
  const cantidad = requerir(minimo.value);
  guardandoMinimo.value = true;
  try {
    const ok = await ejecutar(() =>
      inv.fijarStockMinimo(sucursal, producto, cantidad),
    );
    if (ok && sesion.idSucursal === sucursal && idProducto.value === producto) {
      minimoGuardado.value = cantidad;
      minimo.value = null;
      limpiarOperacion();
      confirmacionPendiente = 'Stock mínimo guardado';
      modalAbierto.value = false;
      await cargarAlertas();
    }
  } finally {
    guardandoMinimo.value = false;
  }
}
async function guardarOperacion() {
  const tipo = operacion.value;
  if (enviando.value || confirmarDescarte.value) return;
  if (tipo === 'stockMinimo') {
    await guardarMinimo();
    return;
  }
  if (
    guardando.value ||
    !tipo ||
    sesion.idSucursal === null ||
    idProducto.value === undefined
  )
    return;
  if (
    !(tipo === 'entrada'
      ? puedeEntradas.value
      : tipo === 'merma'
        ? puedeMermas.value
        : puedeAjustes.value)
  )
    return;
  erroresOperacion.cantidad = errorCantidad(form.cantidad);
  erroresOperacion.motivo =
    tipo !== 'entrada' && !form.motivo.trim() ? 'Indica el motivo.' : '';
  erroresOperacion.referencia =
    tipo !== 'entrada' && !form.referencia.trim()
      ? 'Indica la referencia.'
      : '';
  const primerError = (['cantidad', 'referencia', 'motivo'] as const).find(
    (campo) => erroresOperacion[campo],
  );
  if (primerError) {
    document.getElementById(`${primerError}-movimiento`)?.focus();
    return;
  }
  const sucursal = sesion.idSucursal;
  const producto = idProducto.value;
  const cantidad = requerir(form.cantidad);
  const referencia = form.referencia.trim();
  const motivo = form.motivo.trim();
  const contenido = JSON.stringify({ sucursal, producto, tipo, ...form });
  if (intentoMovimiento?.contenido !== contenido)
    intentoMovimiento = { clave: nuevaClaveIdempotencia(), contenido };
  const clave = intentoMovimiento.clave;
  guardando.value = true;
  try {
    const ok = await ejecutar(() => {
      if (tipo === 'entrada')
        return inv.registrarEntrada(
          sucursal,
          producto,
          {
            cantidad,
            codigoLoteExterno: form.codigoLote.trim() || undefined,
            fechaVencimiento: form.fechaVencimiento || undefined,
            referencia: referencia || undefined,
          },
          clave,
        );
      if (tipo === 'merma')
        return inv.registrarMerma(
          sucursal,
          producto,
          { cantidad, motivo, referencia },
          clave,
        );
      return inv.registrarAjuste(
        sucursal,
        producto,
        { cantidad, incrementar: form.incrementar, motivo, referencia },
        clave,
      );
    });
    if (!ok || sesion.idSucursal !== sucursal || idProducto.value !== producto)
      return;
    limpiarOperacion();
    minimo.value = null;
    confirmacionPendiente =
      tipo === 'merma'
        ? 'Merma registrada'
        : tipo === 'entrada'
          ? 'Entrada registrada'
          : 'Ajuste registrado';
    modalAbierto.value = false;
    await Promise.all([cargarStock(), cargarAlertas()]);
  } finally {
    guardando.value = false;
  }
}

async function revertir(movimiento: inv.Movimiento) {
  if (sesion.idSucursal === null) return;
  const motivo = `Reversión del movimiento #${movimiento.idMovimientoInventario}`;
  if (
    await ejecutar(() =>
      inv.revertirMovimiento(
        requerir(sesion.idSucursal),
        movimiento.idMovimientoInventario,
        motivo,
      ),
    )
  ) {
    message.success('Movimiento revertido');
    await cargarStock();
  }
}

/* ---------- Alertas ---------- */

const alertas = ref<inv.Alerta[]>([]);

async function cargarAlertas() {
  if (sesion.idSucursal === null) return;
  const sucursal = sesion.idSucursal;
  const resultado = await intentar(() => inv.listarAlertas(sucursal));
  if (sesion.idSucursal === sucursal) alertas.value = resultado ?? [];
}

const columnasAlertas: TableColumnsType<inv.Alerta> = [
  { dataIndex: 'nombreProducto', key: 'nombreProducto', title: 'Producto' },
  { key: 'tipo', title: 'Alerta', width: 160 },
  { dataIndex: 'mensaje', key: 'mensaje', title: 'Detalle' },
  { key: 'vence', title: 'Vencimiento', width: 130 },
  { key: 'acciones', title: 'Acciones', width: 180 },
];

async function atenderAlerta(alerta: inv.Alerta, evento: MouseEvent) {
  if (enviando.value || modalAbierto.value) return;
  const sucursal = sesion.idSucursal;
  const articulo = articulos.value.find(
    (a) => a.idProducto === alerta.idProducto,
  );
  if (!articulo) return;
  const disparador = evento.currentTarget;
  if (idProducto.value === articulo.idProducto) void cargarStock();
  idProducto.value = articulo.idProducto;
  await nextTick();
  if (
    sesion.idSucursal !== sucursal ||
    idProducto.value !== articulo.idProducto ||
    !pestanaActiva.value
  ) {
    return;
  }
  const sugerida: null | Operacion =
    alerta.tipo.includes('VENC') && puedeMermas.value
      ? 'merma'
      : puedeEntradas.value
        ? 'entrada'
        : puedeAjustes.value
          ? 'ajuste'
          : null;
  if (sugerida) operacion.value = sugerida;
  abrirGestionInventario();
  if (disparador instanceof HTMLElement) disparadorModal = disparador;
}

/* ---------- Conteo físico ---------- */

const conteo = ref<inv.Conteo | null>(null);
const idsConteo = ref<number[]>([]);
const motivoConteo = ref('');
const cantidadesContadas = reactive<Partial<Record<number, null | number>>>({});
const accionConteo = ref<'cancelar' | 'confirmar' | 'iniciar' | null>(null);
let intentoConteo: undefined | { clave: string; contenido: string };

const filasConteo = computed<inv.DetalleConteo[]>(
  () =>
    conteo.value?.detalles ??
    idsConteo.value.map((idProducto) => ({
      cantidadContada: null,
      cantidadSistema: null,
      diferencia: null,
      idProducto,
    })),
);

const conteoCompleto = computed(
  () =>
    !!conteo.value &&
    filasConteo.value.every((fila) => {
      const cantidad = cantidadesContadas[fila.idProducto];
      return (
        typeof cantidad === 'number' &&
        Number.isFinite(cantidad) &&
        cantidad >= 0
      );
    }),
);

function idInputConteo(idProducto: number) {
  return `cantidad-conteo-${idProducto}`;
}

function registrarCantidad(
  idProducto: number,
  cantidad: null | number | string,
) {
  cantidadesContadas[idProducto] =
    cantidad === null || cantidad === '' ? null : Number(cantidad);
}

function limpiarFormularioConteo() {
  idsConteo.value = [];
  motivoConteo.value = '';
}

async function iniciarConteo() {
  const sucursal = sesion.idSucursal;
  const motivo = motivoConteo.value.trim();
  if (
    accionConteo.value ||
    !puedeConteos.value ||
    conteo.value ||
    sucursal === null ||
    idsConteo.value.length === 0 ||
    !motivo
  )
    return;

  const idProductos = [...idsConteo.value].sort((a, b) => a - b);
  const contenido = JSON.stringify([sucursal, idProductos, motivo]);
  if (intentoConteo?.contenido !== contenido) {
    intentoConteo = { clave: nuevaClaveIdempotencia(), contenido };
  }
  const clave = intentoConteo.clave;
  accionConteo.value = 'iniciar';
  const res = await intentar(() =>
    inv.iniciarConteo(sucursal, { idProductos, motivo }, clave),
  );
  accionConteo.value = null;
  if (!res || sesion.idSucursal !== sucursal) return;
  conteo.value = res;
  for (const detalle of res.detalles) {
    cantidadesContadas[detalle.idProducto] = detalle.cantidadContada;
  }
  const primera = res.detalles[0];
  if (primera) {
    await nextTick();
    document.getElementById(idInputConteo(primera.idProducto))?.focus();
  }
}

async function confirmarConteo() {
  const actual = conteo.value;
  const sucursal = sesion.idSucursal;
  if (
    !actual ||
    sucursal === null ||
    !puedeConteos.value ||
    accionConteo.value ||
    !conteoCompleto.value
  )
    return;
  accionConteo.value = 'confirmar';
  try {
    for (const detalle of actual.detalles) {
      const cantidad = requerir(cantidadesContadas[detalle.idProducto]);
      if (
        detalle.cantidadContada != null &&
        Number(detalle.cantidadContada) === cantidad
      )
        continue;
      const guardado = await intentar(() =>
        inv.contarArticulo(
          sucursal,
          actual.idConteoInventario,
          detalle.idProducto,
          cantidad,
        ),
      );
      if (!guardado || sesion.idSucursal !== sucursal) return;
      conteo.value = guardado;
    }
    const res = await intentar(() =>
      inv.confirmarConteo(sucursal, actual.idConteoInventario),
    );
    if (!res || sesion.idSucursal !== sucursal) return;
    message.success('Conteo confirmado; el inventario fue ajustado');
    intentoConteo = undefined;
    conteo.value = null;
    idsConteo.value = [];
    await cargarStock();
    await cargarAlertas();
  } finally {
    accionConteo.value = null;
  }
}

async function cancelarConteo() {
  const actual = conteo.value;
  const sucursal = sesion.idSucursal;
  if (!actual || sucursal === null || !puedeConteos.value || accionConteo.value)
    return;
  accionConteo.value = 'cancelar';
  const res = await intentar(() =>
    inv.cancelarConteo(sucursal, actual.idConteoInventario),
  );
  accionConteo.value = null;
  if (res && sesion.idSucursal === sucursal) {
    message.info('Conteo cancelado');
    intentoConteo = undefined;
    conteo.value = null;
    limpiarFormularioConteo();
  }
}

const columnasConteo = computed<TableColumnsType<inv.DetalleConteo>>(() => [
  { key: 'producto', title: 'Artículo' },
  ...(conteo.value
    ? [{ key: 'sistema', title: 'En sistema', width: 110 }]
    : []),
  { key: 'contada', title: 'Cantidad contada', width: 160 },
]);

function nombreArticulo(idP: number) {
  return articulos.value.find((a) => a.idProducto === idP)?.nombre ?? `#${idP}`;
}

onMounted(() => {
  void cargarArticulos();
  void cargarAlertas();
});
</script>

<template>
  <Space direction="vertical" :size="16" style="width: 100%">
    <EncabezadoOperacion
      titulo="Inventario"
      icono="lucide:boxes"
      detalle="Control de existencias, movimientos y reposición."
    />
    <div class="navegacion-inventario" role="group" aria-label="Secciones de inventario">
      <Button
        v-for="opcion in SECCIONES"
        :key="opcion.value"
        class="boton-seccion"
        :class="{ 'seccion-activa': seccion === opcion.value }"
        :aria-pressed="seccion === opcion.value"
        @click="seccion = opcion.value"
      >
        <template #icon><IconifyIcon :icon="opcion.icon" class="size-5 shrink-0" aria-hidden="true" /></template>
        <span>{{ opcion.label }}</span>
      </Button>
    </div>

    <Recepciones
      v-if="seccion === 'recepciones'"
      ref="vistaRecepciones"
      :activa="pestanaActiva"
      :articulos="articulos"
      @articulo-creado="incorporarInsumo"
      @guardada="cargarStock"
    />

    <Card v-if="seccion === 'stock'" title="Stock por artículo">
      <template v-if="puedeEntradas" #extra>
        <Button type="primary" @click="abrirRecepcion">Recibir insumos</Button>
      </template>
      <div class="space-y-3">
        <label for="buscar-articulos-inventario" class="block text-sm font-medium">Buscar artículo</label>
        <Input
          id="buscar-articulos-inventario"
          v-model:value="busquedaArticulos"
          allow-clear
          placeholder="Buscar por nombre, tipo o unidad…"
          aria-controls="tarjetas-articulos-inventario"
        >
          <template #prefix>
            <IconifyIcon icon="lucide:search" class="size-4 text-muted-foreground" aria-hidden="true" />
          </template>
        </Input>
        <p class="text-sm text-muted-foreground" role="status">
          {{ cargandoArticulos ? 'Cargando artículos…' : errorArticulos ? 'No se pudieron cargar los artículos.' : `${articulosFiltrados.length} de ${articulos.length} artículos` }}
        </p>
        <div
          id="tarjetas-articulos-inventario"
          role="region"
          aria-label="Artículos de inventario"
          :aria-busy="cargandoArticulos"
          tabindex="0"
          class="max-h-[min(460px,55dvh)] overflow-y-auto overscroll-contain rounded-lg border border-border bg-muted/30 p-3 focus-visible:outline focus-visible:outline-2 focus-visible:outline-primary"
        >
          <div v-if="cargandoArticulos" class="py-10 text-center text-muted-foreground">Cargando artículos…</div>
          <div v-else-if="errorArticulos" class="space-y-3 py-8 text-center">
            <p>No se pudieron cargar los artículos.</p>
            <Button @click="cargarArticulos">Reintentar</Button>
          </div>
          <div v-else-if="!articulos.length" class="py-10 text-center text-muted-foreground">No hay artículos de inventario disponibles.</div>
          <div v-else-if="!articulosFiltrados.length" class="space-y-3 py-8 text-center">
            <p class="text-muted-foreground">No hay coincidencias para «{{ busquedaArticulos }}».</p>
            <Button @click="busquedaArticulos = ''">Limpiar búsqueda</Button>
          </div>
          <WorkbenchProject
            v-else
            :items="tarjetasArticulos"
            title="Artículos disponibles"
            class="tarjetas-inventario"
          >
            <template #content="{ item }">
              <button
                v-if="puedeEditarIcono"
                type="button"
                :disabled="guardandoIcono || enviando"
                :aria-label="`Cambiar icono de ${item.title}`"
                title="Cambiar icono"
                aria-haspopup="dialog"
                class="absolute right-3 top-3 z-20 flex size-8 items-center justify-center rounded-lg border border-primary/30 bg-background text-primary hover:bg-primary/10 focus-visible:outline focus-visible:outline-2 focus-visible:outline-primary disabled:cursor-not-allowed disabled:opacity-50"
                @click.stop="abrirEditorIcono(item, $event)"
              >
                <IconifyIcon icon="lucide:pencil" class="size-4" aria-hidden="true" />
              </button>
              <p class="mt-4 text-sm text-muted-foreground">{{ item.group }} · {{ item.content }}</p>
              <button
                type="button"
                :disabled="enviando"
                :aria-label="`Gestionar inventario de ${item.title}`"
                :aria-current="String(idProducto) === item.url ? 'true' : undefined"
                aria-haspopup="dialog"
                class="absolute inset-0 z-10 cursor-pointer rounded-xl focus-visible:outline focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary disabled:cursor-not-allowed"
                @click.stop="seleccionarTarjeta(item, $event)"
              >
                <span class="sr-only">Gestionar inventario de {{ item.title }}</span>
              </button>
            </template>
            <template #footer>
              <div class="mt-4 flex items-center justify-between gap-2 border-t border-primary/20 pt-3 text-sm font-semibold text-primary">
                <span>Gestionar inventario</span>
                <IconifyIcon icon="lucide:arrow-right" class="size-4 shrink-0" aria-hidden="true" />
              </div>
            </template>
          </WorkbenchProject>
        </div>
        <p class="text-sm text-muted-foreground">Selecciona un artículo para consultar sus existencias y gestionar el inventario.</p>
      </div>
    </Card>

    <Card v-else-if="seccion === 'alertas'" title="Alertas de inventario">
      <template #extra>
        <Space>
          <Button v-if="puedeEntradas" type="primary" size="small" @click="abrirRecepcion">
            Ir a recepciones
          </Button>
          <Button size="small" @click="cargarAlertas">Actualizar</Button>
        </Space>
      </template>
      <Table
        :columns="columnasAlertas"
        :data-source="alertas"
        :pagination="false"
        :scroll="{ x: 640 }"
        row-key="idProducto"
        size="middle"
      >
        <template #bodyCell="{ column, record }">
          <template v-if="column.key === 'tipo'">
            <Tag :color="record.tipo.includes('VENC') ? 'red' : 'orange'">
              {{ record.tipo }}
            </Tag>
          </template>
          <template v-else-if="column.key === 'vence'">
            {{ record.fechaVencimiento ?? '—' }}
          </template>
          <template v-else-if="column.key === 'acciones'">
            <Button
              size="small"
              type="primary"
              ghost
              :disabled="enviando"
              @click="atenderAlerta(record as inv.Alerta, $event)"
            >
              {{ record.tipo.includes('VENC') && puedeMermas ? 'Registrar merma' : puedeEntradas ? 'Reponer / gestionar' : 'Gestionar' }}
            </Button>
          </template>
        </template>
      </Table>
      <span v-if="!alertas.length" class="text-gray-400">Sin alertas activas.</span>
    </Card>

    <Card
      v-else-if="seccion === 'conteos'"
      class="max-w-4xl"
      title="Conteo físico"
    >
      <template v-if="puedeConteos" #extra>
        <Button
          v-if="conteo"
          danger
          :disabled="accionConteo === 'confirmar'"
          :loading="accionConteo === 'cancelar'"
          @click="cancelarConteo"
        >
          Cancelar conteo
        </Button>
        <Button
          v-else-if="idsConteo.length || motivoConteo"
          :disabled="accionConteo !== null"
          @click="limpiarFormularioConteo"
        >
          Limpiar formulario
        </Button>
      </template>
      <Alert
        v-if="!puedeConteos"
        type="info"
        show-icon
        message="Necesita permiso para realizar conteos."
      />

      <div v-else class="space-y-4">
        <div
          v-if="!conteo"
          class="grid items-end gap-3 sm:grid-cols-2 lg:grid-cols-[minmax(0,1fr)_minmax(0,1fr)_auto]"
        >
          <label class="grid min-w-0 gap-1.5">
            <span>Artículos a contar</span>
            <Select
              v-model:value="idsConteo"
              mode="multiple"
              show-search
              option-filter-prop="label"
              :max-tag-count="2"
              :disabled="accionConteo !== null"
              placeholder="Buscar artículos"
              :options="
                articulos.map((a) => ({ label: a.nombre, value: a.idProducto }))
              "
            />
          </label>
          <label class="grid gap-1.5">
            <span>Motivo</span>
            <Input
              v-model:value="motivoConteo"
              :disabled="accionConteo !== null"
              :maxlength="240"
            />
          </label>
          <Button
            class="justify-self-start"
            type="primary"
            :disabled="!idsConteo.length || !motivoConteo.trim()"
            :loading="accionConteo === 'iniciar'"
            @click="iniciarConteo"
          >
            Iniciar conteo
          </Button>
        </div>
        <div v-else class="flex flex-wrap items-center gap-2 text-sm">
          <strong>Conteo #{{ conteo.idConteoInventario }}</strong>
          <Tag>{{ etiquetaEstado(conteo.estado) }}</Tag>
        </div>

        <template v-if="filasConteo.length">
          <Table
            :columns="columnasConteo"
            :data-source="filasConteo"
            :pagination="false"
            :scroll="{ x: 360 }"
            row-key="idProducto"
            size="small"
          >
            <template #bodyCell="{ column, record }">
              <template v-if="column.key === 'producto'">
                {{ nombreArticulo(record.idProducto) }}
              </template>
              <template v-else-if="column.key === 'sistema'">
                {{ formatearCantidad(record.cantidadSistema) }}
              </template>
              <template v-else-if="column.key === 'contada'">
                <InputNumber
                  :id="idInputConteo(record.idProducto)"
                  :value="
                    conteo ? cantidadesContadas[record.idProducto] : undefined
                  "
                  :aria-label="`Cantidad contada de ${nombreArticulo(record.idProducto)}`"
                  :disabled="!conteo || accionConteo !== null"
                  :min="0"
                  :precision="6"
                  style="width: 100%"
                  @update:value="
                    (cantidad) => registrarCantidad(record.idProducto, cantidad)
                  "
                />
              </template>
            </template>
          </Table>
          <p v-if="!conteo" class="text-xs text-muted-foreground">
            Inicia el conteo para ingresar las cantidades.
          </p>
        </template>

        <div v-if="conteo" class="flex flex-wrap gap-2">
          <Button
            type="primary"
            :disabled="!conteoCompleto || accionConteo === 'cancelar'"
            :loading="accionConteo === 'confirmar'"
            @click="confirmarConteo"
          >
            Confirmar conteo
          </Button>
        </div>
      </div>
    </Card>

    <Modal
      :open="pestanaActiva && seccion === 'stock' && !!articuloIcono"
      :after-close="alCerrarEditorIcono"
      :closable="false"
      :keyboard="!guardandoIcono"
      :mask-closable="false"
      wrap-class-name="modal-gestion-inventario"
      width="min(680px, calc(100vw - 32px))"
      centered
      @cancel="cerrarEditorIcono"
    >
      <template #title>
        <div class="flex items-start justify-between gap-4">
          <div class="min-w-0">
            <h2 class="text-base font-semibold">Cambiar icono</h2>
            <p class="mt-1 break-words text-sm font-normal text-muted-foreground">{{ articuloIcono?.nombre }}</p>
          </div>
          <button type="button" class="cerrar-gestion-inventario" aria-label="Cerrar" :disabled="guardandoIcono" @click="cerrarEditorIcono">
            <IconifyIcon icon="lucide:x" class="size-5" aria-hidden="true" />
          </button>
        </div>
      </template>
      <form id="formulario-icono-inventario" class="space-y-4" @submit.prevent="guardarIcono">
        <div class="flex items-center gap-3 rounded-lg bg-primary/5 p-3" aria-label="Vista previa del icono">
          <IconifyIcon :icon="iconoProducto(iconoElegido)" class="size-10 text-primary" aria-hidden="true" />
          <span class="break-words font-medium">{{ articuloIcono?.nombre }}</span>
        </div>
        <SelectorIconoProducto v-model="iconoElegido" :disabled="guardandoIcono || confirmarDescarteIcono" />
        <p v-if="errorIcono" class="text-sm text-destructive" role="alert">{{ errorIcono }}</p>
      </form>
      <template #footer>
        <div v-if="confirmarDescarteIcono" class="space-y-3 text-left" role="alert">
          <p>Has cambiado la selección. ¿Quieres descartarla y cerrar?</p>
          <div class="flex flex-wrap justify-end gap-2">
            <Button id="seguir-eligiendo-icono" @click="seguirEligiendoIcono">Seguir eligiendo</Button>
            <Button danger @click="articuloIcono = null">Descartar cambios</Button>
          </div>
        </div>
        <div v-else class="flex justify-end">
          <Button type="primary" html-type="submit" form="formulario-icono-inventario" :loading="guardandoIcono" :disabled="!puedeEditarIcono || iconoElegido === (articuloIcono?.icono ?? null)">Guardar icono</Button>
        </div>
      </template>
    </Modal>

    <Modal
      :open="pestanaActiva && (seccion === 'stock' || seccion === 'alertas') && modalAbierto"
      :after-close="alCerrarModal"
      :closable="false"
      :keyboard="!enviando"
      :mask-closable="false"
      wrap-class-name="modal-gestion-inventario"
      width="min(1080px, calc(100vw - 32px))"
      centered
      @cancel="solicitarCierreModal"
    >
      <template #title>
        <div class="flex items-start justify-between gap-4">
          <div class="min-w-0">
            <h2 class="text-base font-semibold">Gestionar inventario</h2>
            <p class="mt-1 break-words text-sm font-normal text-muted-foreground">{{ articuloSel?.nombre }} · {{ etiquetaUnidad }}</p>
          </div>
          <button type="button" class="cerrar-gestion-inventario" aria-label="Cerrar" title="Cerrar" :disabled="enviando" @click="solicitarCierreModal">
            <IconifyIcon icon="lucide:x" class="size-5" aria-hidden="true" />
          </button>
        </div>
      </template>
      <div ref="cuerpoModal" class="space-y-4">
        <div class="grid grid-cols-2 gap-2 rounded-lg border border-border bg-muted/50 px-3 py-2 sm:grid-cols-4" aria-label="Existencias actuales">
          <div v-for="item in [{ nombre: 'Físico', valor: saldo?.saldoFisico }, { nombre: 'Reservado', valor: saldo?.reservado }, { nombre: 'Disponible', valor: saldo?.disponible }, { nombre: 'Vencido', valor: saldo?.vencido }]" :key="item.nombre" class="text-sm">
            <span class="text-muted-foreground">{{ item.nombre }}: </span><strong>{{ formatearCantidad(item.valor) }} {{ etiquetaUnidad }}</strong>
          </div>
        </div>
        <Alert v-if="errorStock" type="error" message="No se pudo cargar todo el inventario. Reintenta antes de registrar un movimiento.">
          <template #action><Button size="small" @click="cargarStock">Reintentar</Button></template>
        </Alert>
        <p v-else-if="cargandoStock" role="status" class="text-sm text-muted-foreground">Cargando existencias y movimientos…</p>
        <div v-if="opcionesOperacion.length" class="space-y-2">
          <p id="elegir-operacion-inventario" class="text-sm font-medium">¿Qué necesitas hacer?</p>
          <Segmented :value="operacion ?? undefined" :options="opcionesOperacion" :disabled="enviando || confirmarDescarte" class="selector-operacion-inventario" aria-labelledby="elegir-operacion-inventario" block @change="abrirOperacion" />
        </div>
        <template v-if="operacion">
          <details v-if="modalAbierto" :key="operacion" class="rounded-lg border-l-4" :class="[operacion === 'merma' ? 'panel-merma' : 'border-l-primary bg-primary/5']">
            <summary class="cursor-pointer rounded-lg px-4 py-3 font-semibold focus-visible:outline focus-visible:outline-2 focus-visible:outline-primary">
              Ayuda sobre esta operación
            </summary>
            <div class="px-4 pb-3">
              <h3 class="font-semibold">{{ AYUDA_OPERACION[operacion].titulo }}</h3>
              <p class="mt-1 text-sm">{{ AYUDA_OPERACION[operacion].descripcion }}</p>
              <p class="mt-2 text-sm text-muted-foreground">{{ AYUDA_OPERACION[operacion].ejemplo }}</p>
            </div>
          </details>
          <form id="formulario-gestion-inventario" @submit.prevent="guardarOperacion">
            <fieldset :disabled="enviando || confirmarDescarte" class="grid min-w-0 gap-4 sm:grid-cols-2 lg:grid-cols-3">
              <template v-if="operacion === 'stockMinimo'">
                <label for="cantidad-minima" class="grid content-start gap-1.5">
                  <span class="font-medium">Nuevo mínimo ({{ etiquetaUnidad }})</span>
                  <InputNumber id="cantidad-minima" v-model:value="minimo" :disabled="enviando || confirmarDescarte" :min="0" :status="errorMinimo ? 'error' : undefined" :aria-invalid="!!errorMinimo" aria-describedby="ayuda-minimo error-minimo" placeholder="Ej.: 5" style="width: 100%" />
                  <span v-if="errorMinimo" id="error-minimo" class="text-xs text-destructive">{{ errorMinimo }}</span>
                </label>
                <p id="ayuda-minimo" class="self-center text-sm text-muted-foreground sm:col-span-1 lg:col-span-2">{{ minimoGuardado === null ? 'Introduce el mínimo que deseas guardar. Esta vista no permite consultar el mínimo guardado anteriormente.' : `Último mínimo guardado en esta sesión: ${formatearCantidad(minimoGuardado)} ${etiquetaUnidad}.` }}</p>
              </template>
              <template v-else>
                <label for="cantidad-movimiento" class="grid content-start gap-1.5">
                  <span class="font-medium">{{ operacion === 'entrada' ? 'Cantidad recibida' : operacion === 'merma' ? 'Cantidad perdida' : 'Cantidad a sumar o restar' }} ({{ etiquetaUnidad }}) *</span>
                  <InputNumber id="cantidad-movimiento" v-model:value="form.cantidad" :disabled="enviando || confirmarDescarte" :min="0" :status="erroresOperacion.cantidad ? 'error' : undefined" :aria-invalid="!!erroresOperacion.cantidad" aria-describedby="error-cantidad-movimiento" style="width: 100%" />
                  <span v-if="erroresOperacion.cantidad" id="error-cantidad-movimiento" class="text-xs text-destructive">{{ erroresOperacion.cantidad }}</span>
                </label>
                <template v-if="operacion === 'entrada'">
                  <label for="lote-movimiento" class="grid content-start gap-1.5">
                    <span class="font-medium">Código de lote (opcional)</span>
                    <Input id="lote-movimiento" v-model:value="form.codigoLote" :maxlength="120" placeholder="Código del envase o proveedor" />
                  </label>
                  <label for="vencimiento-movimiento" class="grid content-start gap-1.5">
                    <span class="font-medium">Vencimiento (opcional)</span>
                    <Input id="vencimiento-movimiento" v-model:value="form.fechaVencimiento" type="date" />
                  </label>
                </template>
                <label v-if="operacion === 'ajuste'" for="sentido-movimiento" class="grid content-start gap-1.5">
                  <span class="font-medium">¿Cómo corregir el stock?</span>
                  <Select id="sentido-movimiento" :value="form.incrementar ? 'SUMAR' : 'RESTAR'" :disabled="enviando || confirmarDescarte" :options="[{ label: 'Sumar existencias', value: 'SUMAR' }, { label: 'Restar existencias', value: 'RESTAR' }]" @change="(v) => (form.incrementar = v === 'SUMAR')" />
                </label>
                <label for="referencia-movimiento" class="grid content-start gap-1.5" :class="[operacion === 'entrada' ? 'sm:col-span-2 lg:col-span-3' : '']">
                  <span class="font-medium">Referencia {{ operacion === 'entrada' ? '(opcional)' : '*' }}</span>
                  <Input id="referencia-movimiento" v-model:value="form.referencia" :maxlength="160" :placeholder="operacion === 'entrada' ? 'Ej.: Factura 123 / entrega del proveedor' : operacion === 'merma' ? 'Ej.: Incidencia de almacén del 29/12' : 'Ej.: Revisión de almacén del 29/12'" :status="erroresOperacion.referencia ? 'error' : undefined" :aria-invalid="!!erroresOperacion.referencia" aria-describedby="ayuda-referencia-movimiento error-referencia-movimiento" />
                  <span id="ayuda-referencia-movimiento" class="text-xs text-muted-foreground">Documento o identificación para localizar este movimiento después.</span>
                  <span v-if="erroresOperacion.referencia" id="error-referencia-movimiento" class="text-xs text-destructive">{{ erroresOperacion.referencia }}</span>
                </label>
                <label v-if="operacion !== 'entrada'" for="motivo-movimiento" class="grid content-start gap-1.5 sm:col-span-2" :class="[operacion === 'ajuste' ? 'lg:col-span-3' : '']">
                  <span class="font-medium">Motivo *</span>
                  <Input id="motivo-movimiento" v-model:value="form.motivo" :maxlength="240" :placeholder="operacion === 'merma' ? 'Ej.: Botellas rotas al descargar' : 'Explica por qué existe esta diferencia'" :status="erroresOperacion.motivo ? 'error' : undefined" :aria-invalid="!!erroresOperacion.motivo" aria-describedby="error-motivo-movimiento" />
                  <span v-if="erroresOperacion.motivo" id="error-motivo-movimiento" class="text-xs text-destructive">{{ erroresOperacion.motivo }}</span>
                </label>
              </template>
            </fieldset>
          </form>
        </template>
        <details
          class="mt-3 rounded-lg border border-border"
        >
          <summary
            id="historial-movimientos-inventario"
            class="cursor-pointer bg-muted px-4 py-3 font-semibold focus-visible:outline focus-visible:outline-2 focus-visible:outline-primary"
          >
            Historial de movimientos
            <span class="font-normal text-muted-foreground">·
              {{
                cargandoStock
                  ? 'Cargando…'
                  : errorStock
                    ? 'Carga incompleta'
                    : `${movimientos.length} registros`
              }}</span><Tag
              v-if="!cargandoStock && !errorStock && mermas.length"
              color="orange"
              class="ml-2"
              >
{{ mermas.length }} de merma
</Tag>
          </summary>
          <div
            class="flex flex-wrap items-center justify-between gap-2 px-3 pt-3"
          >
            <div class="flex flex-wrap items-center gap-2">
              <span
                v-if="!cargandoStock && !errorStock"
                class="text-sm text-muted-foreground"
                >{{
                  mermas.length
                    ? `${mermas.length} ${mermas.length === 1 ? 'movimiento de merma registrado' : 'movimientos de merma registrados'}`
                    : 'Sin mermas registradas'
                }}</span>
              <Button
                :type="soloMermas ? 'primary' : 'default'"
                :aria-pressed="soloMermas"
                @click="soloMermas = !soloMermas"
                >
{{ soloMermas ? 'Ver todos' : 'Ver mermas' }}
</Button>
            </div>
          </div>

          <Table
            class="mt-2"
            :columns="columnasMovimientos"
            :data-source="movimientosVisibles"
            :loading="cargandoStock"
            :pagination="{
              current: paginaMovimientos,
              pageSize: 5,
              showSizeChanger: false,
              onChange: (pagina: number) => (paginaMovimientos = pagina),
            }"
            :scroll="{ x: 760 }"
            row-key="idMovimientoInventario"
            size="small"
          >
            <template #bodyCell="{ column, record }">
              <template v-if="column.key === 'fecha'">
                {{ formatearFechaHora(record.fechaMovimiento) }}
              </template>
              <template v-else-if="column.key === 'tipo'">
                {{
                  record.tipo === 'MERMA'
                    ? 'Merma'
                    : etiquetaEstado(record.tipo)
                }}
              </template>
              <template v-else-if="column.key === 'cantidad'">
                {{ formatearCantidad(record.cantidad) }} {{ etiquetaUnidad }}
              </template>
              <template v-else-if="column.key === 'acciones' && puedeAjustes">
                <Popconfirm
                  title="¿Revertir este movimiento?"
                  ok-text="Revertir"
                  cancel-text="Cancelar"
                  @confirm="revertir(record as inv.Movimiento)"
                >
                  <Button size="small" danger>Revertir</Button>
                </Popconfirm>
              </template>
            </template>
          </Table>
        </details>
      </div>
      <template #footer>
        <div v-if="confirmarDescarte" class="space-y-3 text-left" role="alert">
          <p class="font-medium">{{ operacionPendiente ? 'Tienes cambios sin guardar. ¿Quieres descartarlos para cambiar de sección?' : 'Tienes cambios sin guardar. ¿Quieres descartarlos y cerrar?' }}</p>
          <div class="flex flex-wrap justify-end gap-2">
            <Button id="seguir-editando-inventario" @click="seguirEditandoModal">Seguir editando</Button>
            <Button danger @click="descartarCambiosModal">{{ operacionPendiente ? 'Descartar y cambiar' : 'Descartar cambios' }}</Button>
          </div>
        </div>
        <div v-else class="flex flex-wrap items-center justify-between gap-3">
          <span v-if="operacion" class="text-xs text-muted-foreground">{{ operacion === 'stockMinimo' ? 'Configura una alerta; no modifica las existencias.' : '* Campos obligatorios. Revisa los datos antes de registrar.' }}</span>
          <Button v-if="operacion" type="primary" html-type="submit" form="formulario-gestion-inventario" :loading="enviando" :disabled="!operacion || (operacion !== 'stockMinimo' && (cargandoStock || errorStock))">
            {{ operacion ? TITULO_OPERACION[operacion] : 'Guardar' }}
          </Button>
        </div>
      </template>
    </Modal>
  </Space>
</template>

<style scoped>
.navegacion-inventario { display: grid; grid-template-columns: repeat(auto-fit, minmax(min(100%, 160px), 1fr)); gap: 8px; padding: 8px; border: 1px solid hsl(var(--border)); border-radius: 14px; background: hsl(var(--background)); }
.navegacion-inventario .boton-seccion { display: flex; min-width: 0; height: auto; min-height: 48px; align-items: center; justify-content: center; gap: 8px; padding: 10px 12px; border: 1px solid hsl(var(--border)); border-radius: 10px; color: hsl(var(--foreground)); background: hsl(var(--muted) / 35%); font-weight: 600; white-space: normal; }
.navegacion-inventario .boton-seccion > span { margin-inline-start: 0; }
.navegacion-inventario .boton-seccion:hover { border-color: hsl(var(--primary)); color: hsl(var(--primary)); background: hsl(var(--primary) / 8%); }
.navegacion-inventario .seccion-activa, .navegacion-inventario .seccion-activa:hover { border-color: hsl(var(--primary)); color: hsl(var(--primary-foreground)); background: hsl(var(--primary)); box-shadow: 0 2px 6px hsl(var(--primary) / 20%); }
.navegacion-inventario .boton-seccion:focus-visible { outline: 2px solid hsl(var(--primary)); outline-offset: 2px; }
.tarjetas-inventario :deep([data-slot='card-content']) {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(min(100%, 240px), 1fr));
  gap: 12px;
  padding: 0 12px;
}
.tarjetas-inventario :deep(.group) {
  position: relative;
  min-width: 0;
  width: auto;
  border: 1px solid hsl(var(--primary) / 30%);
  border-radius: 12px;
  background: hsl(var(--primary) / 4%);
  box-shadow: 0 2px 6px hsl(var(--foreground) / 6%);
}
.tarjetas-inventario :deep(.group:hover),
.tarjetas-inventario :deep(.group:focus-within),
.tarjetas-inventario :deep(.group:has(button[aria-current='true'])) {
  border-color: hsl(var(--primary));
  background: hsl(var(--primary) / 9%);
  box-shadow: 0 4px 12px hsl(var(--primary) / 15%);
}
.tarjetas-inventario :deep(.group > .flex:first-child) {
  padding-right: 28px;
}
.tarjetas-inventario :deep(.group > .flex:first-child > :first-child) {
  flex-shrink: 0;
  box-sizing: content-box;
  padding: 10px;
  border-radius: 12px;
  background: hsl(var(--primary) / 12%);
}
.tarjetas-inventario :deep(.group > .flex:first-child > :last-child) {
  min-width: 0;
  overflow-wrap: anywhere;
}
:global(.modal-gestion-inventario .ant-modal-content) {
  display: flex;
  flex-direction: column;
  max-height: calc(100dvh - 32px);
  padding: 0;
  overflow: hidden;
}
:global(.modal-gestion-inventario .ant-modal-header) {
  flex-shrink: 0;
  margin: 0;
  padding: 16px 24px;
  border-bottom: 1px solid hsl(var(--border));
  background: hsl(var(--accent));
}
:global(.modal-gestion-inventario .ant-modal-body) {
  min-height: 0;
  padding: 20px 24px;
  overflow-y: auto;
}
:global(.modal-gestion-inventario .ant-modal-footer) {
  flex-shrink: 0;
  margin: 0;
  padding: 12px 24px;
  border-top: 1px solid hsl(var(--border));
}
.cerrar-gestion-inventario {
  display: inline-flex;
  flex-shrink: 0;
  align-items: center;
  justify-content: center;
  width: 32px;
  height: 32px;
  border: 1px solid hsl(var(--destructive));
  border-radius: 6px;
  color: hsl(var(--destructive));
  background: hsl(var(--destructive) / 10%);
  cursor: pointer;
}
.cerrar-gestion-inventario:focus-visible {
  outline: 2px solid hsl(var(--destructive));
  outline-offset: 2px;
}
.cerrar-gestion-inventario:disabled { cursor: not-allowed; opacity: 0.5; }
@media (max-width: 575px) {
  :global(.modal-gestion-inventario .ant-modal-header),
  :global(.modal-gestion-inventario .ant-modal-body),
  :global(.modal-gestion-inventario .ant-modal-footer) { padding: 12px; }
  .selector-operacion-inventario :deep(.ant-segmented-group) { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); }
}

.panel-merma {
  background: hsl(var(--warning) / 8%);
  border-left-color: hsl(var(--warning));
}
</style>
