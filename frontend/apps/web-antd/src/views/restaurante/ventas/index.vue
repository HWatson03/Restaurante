<script lang="ts" setup>
import type { TableColumnsType } from 'ant-design-vue';

import type { EstadoCocina, Pendiente } from '#/api/restaurante/cocina';

import { computed, nextTick, onActivated, onDeactivated, onMounted, onUnmounted, reactive, ref, watch } from 'vue';
import { useRouter } from 'vue-router';

import { IconifyIcon } from '@vben/icons';

import {
  Alert,
  Button,
  Card,
  Checkbox,
  Drawer,
  Input,
  InputNumber,
  Popover,
  Select,
  Table,
  Tag,
} from 'ant-design-vue';

import * as apiCaja from '#/api/restaurante/caja';
import * as api from '#/api/restaurante/catalogo';
import { estadoCocina, registrarCocina } from '#/api/restaurante/cocina';
import { suscribirEventosCocina } from '#/api/restaurante/cocina-eventos';
import * as ventas from '#/api/restaurante/ventas';
import { useSesionStore } from '#/store/sesion';
import { disponibilidad, existenciasConCarrito, resumirExistencias } from '#/utils/cocina';
import { nuevaClaveIdempotencia } from '#/utils/idempotencia';
import { notificarApi, notificarExito } from '#/utils/notificaciones-api';
import { paginasSiguientes } from '#/utils/paginacion';
import { usePestanaActiva } from '#/utils/pestana-activa';
import {
  formatearFechaHora,
  formatearMonto,
  intentar,
  requerir,
} from '#/utils/restaurante';
import { calcularCobro } from '#/utils/venta';

import DialogoAbrirCaja from '../caja/DialogoAbrirCaja.vue';
import DialogoRegistrarGasto from '../caja/DialogoRegistrarGasto.vue';

import CartaVenta from './CartaVenta.vue';
import CocinaViva from './CocinaViva.vue';
import DialogoVentas from './DialogoVentas.vue';

defineOptions({ name: 'Ventas' });

const router = useRouter();
const pestanaActiva = usePestanaActiva();

const sesion = useSesionStore();
const puedeCobrar = computed(() => sesion.tiene('ventas.cobrar'));
const puedeDevolver = computed(() => sesion.tiene('ventas.devolver'));
const puedeConsumo = computed(() => sesion.tiene('ventas.cobrar'));
const puedeEditarMenu = computed(() => sesion.tiene('menu.editar'));
const puedeVerTurnoCaja = computed(() =>
  sesion.tieneAlguno([
    'gastos.consultar',
    'caja.abrir',
    'caja.cerrar',
    'ventas.cobrar',
  ]),
);
const puedeAbrirCaja = computed(() => sesion.tiene('caja.abrir'));
const puedeRegistrarGasto = computed(() => sesion.tiene('gastos.registrar'));

const turnoCaja = ref<apiCaja.Turno | null>(null);
const cargandoTurnoCaja = ref(false);
const modalAbrirCaja = ref(false);
const modalGastoCaja = ref(false);
let versionTurnoCaja = 0;

const sesionCajaAbierta = computed(() => turnoCaja.value?.sesionAbierta ?? null);
const esMiCaja = computed(
  () =>
    !!sesionCajaAbierta.value &&
    sesionCajaAbierta.value.idResponsable !== null &&
    sesionCajaAbierta.value.idResponsable === sesion.identidad?.idUsuario,
);
const disponibleCaja = computed(
  () => sesionCajaAbierta.value?.efectivoEsperado ?? 0,
);

async function cargarTurnoCaja() {
  const id = sesion.idSucursal;
  if (id === null || !puedeVerTurnoCaja.value) {
    turnoCaja.value = null;
    return;
  }
  const version = ++versionTurnoCaja;
  cargandoTurnoCaja.value = true;
  const datos = await intentar(() => apiCaja.obtenerTurno(id));
  if (id !== sesion.idSucursal || version !== versionTurnoCaja) return;
  turnoCaja.value = datos ?? null;
  cargandoTurnoCaja.value = false;
}
function avisar(mensaje: string) {
  notificarApi({ clave: 'ventas-revision', mensaje, tipo: 'warning', titulo: 'Revisa los datos' });
}
function notificarVenta(titulo: string) { notificarExito(titulo, 'ventas-operacion'); }
let confirmacionPendiente = '';
function alCerrarDialogo() {
  if (!confirmacionPendiente || !pestanaActiva.value) return;
  const titulo = confirmacionPendiente;
  confirmacionPendiente = '';
  notificarVenta(titulo);
}


type PanelSecundario = 'cocina' | 'consulta' | 'consumo' | 'pendientes';
const panelAbierto = ref<null | PanelSecundario>(null);
const panelesMontados = reactive<Record<PanelSecundario, boolean>>({
  cocina: false,
  consulta: false,
  consumo: false,
  pendientes: false,
});
const cuerpoPanel = ref<HTMLElement>();
let disparadorPanel: HTMLElement | undefined;
const cocina = ref<EstadoCocina>();
const cocinaEnVivo = ref(false);
const desactualizada = ref(false);
const actualizandoCocina = ref(false);
const ultimaConsultaCocina = ref<null | number>(null);
const insumos = ref<api.Producto[]>([]);
const nombreReferencia = ref('');
const paraLlevar = ref(false);
const tamanoConfirmado = ref(false);
const reserva = ref<Pendiente[]>([]);
const accesoCocina = computed(() => sesion.tiene('cocina.consultar'));
const cuenta = computed(() => new Set(cocina.value?.pendientes.map(p => p.id_despacho)).size);
const resumenCocina = computed(() => resumirExistencias(cocina.value?.existencias ?? []));
const tieneTandasCocina = computed(() => (cocina.value?.existencias.length ?? 0) > 0);
const panelOcupado = computed(() => operandoPedido.value || devolviendo.value);
const tieneBorradorConsumo = computed(() => Boolean(consumo.idProducto || consumo.motivo.trim()));
const tieneBorradorDevolucion = computed(() =>
  mostrarDevolucion.value &&
  (Boolean(devolucion.motivo.trim()) ||
    Object.values(devolucion.cantidades).some((v) => Number(v ?? 0) > 0)),
);
const tituloPanel = computed(() => {
  switch (panelAbierto.value) {
    case 'cocina': return 'Cocina en vivo';
    case 'consulta': return 'Historial · Ventas del turno';
    case 'consumo': return 'Registrar consumo interno';
    case 'pendientes': return `Pedidos pendientes (${cuenta.value})`;
    default: return '';
  }
});
const subtituloPanel = computed(() => {
  switch (panelAbierto.value) {
    case 'cocina': return 'Gestiona tandas y existencias sin perder tu pedido actual.';
    case 'consulta': return 'Consulta ventas, corrige pagos, imprime comprobantes o registra devoluciones.';
    case 'consumo': return 'Salida de productos sin ingreso de dinero. Tus datos se conservan si cierras el panel.';
    case 'pendientes': return 'Retoma reservas o entrega pedidos listos manteniendo tu carta intacta.';
    default: return '';
  }
});

function enfocarPanel() {
  void nextTick(() => {
    const contenedor = cuerpoPanel.value?.querySelector<HTMLElement>('[data-panel-activo="true"]');
    contenedor?.querySelector<HTMLElement>('input:not([type="hidden"]):not(:disabled), textarea:not(:disabled), button:not(:disabled)')?.focus({ preventScroll: true });
  });
}
function abrirPanel(panel: PanelSecundario) {
  if (panelOcupado.value) return;
  if (panelAbierto.value === null) {
    disparadorPanel = document.activeElement instanceof HTMLElement ? document.activeElement : undefined;
  }
  panelesMontados[panel] = true;
  panelAbierto.value = panel;
  enfocarPanel();
  if (panel === 'consulta') {
    void cargarTurno();
  } else if ((panel === 'cocina' || panel === 'pendientes') && accesoCocina.value) {
    void actualizarCocina();
  }
}
function cerrarPanel() {
  if (panelOcupado.value) return;
  panelAbierto.value = null;
}
function alCambiarAperturaPanel(abierto: boolean) {
  if (abierto) {
    enfocarPanel();
  } else if (disparadorPanel?.isConnected) {
    disparadorPanel.focus({ preventScroll: true });
  }
}
function irACocinaCompleta() {
  if (panelOcupado.value) return;
  panelAbierto.value = null;
  void router.push('/cocina');
}
function actualizarEstadoRapido() {
  void cargarTurnoCaja();
  if (accesoCocina.value) void actualizarCocina();
}

let consulta = 0;
let reloj: number | undefined;
let detenerSse: (() => void) | null = null;
async function actualizarCocina() {
  const id = sesion.idSucursal;
  if (!accesoCocina.value || id === null) return;
  const orden = ++consulta;
  actualizandoCocina.value = true;
  try {
    const datos = await intentar(() => estadoCocina(id));
    if (orden !== consulta || id !== sesion.idSucursal) return;
    desactualizada.value = !datos;
    if (datos) {
      cocina.value = datos;
      ultimaConsultaCocina.value = Date.now();
    }
  } finally {
    if (orden === consulta) actualizandoCocina.value = false;
  }
}
function conectarSseCocina() {
  detenerSse?.();
  detenerSse = null;
  cocinaEnVivo.value = false;
  const id = sesion.idSucursal;
  if (!accesoCocina.value || id === null) return;
  detenerSse = suscribirEventosCocina(id, {
    alCambiar: () => {
      if (id === sesion.idSucursal) void actualizarCocina();
    },
    alEstado: (conectado) => {
      if (id === sesion.idSucursal) cocinaEnVivo.value = conectado;
    },
  });
}
function iniciarActualizacion() {
  if (reloj !== undefined) return;
  void actualizarCocina();
  conectarSseCocina();
  reloj = window.setInterval(() => {
    if (!document.hidden && !cocinaEnVivo.value) void actualizarCocina();
  }, 30_000);
}
function pausar() {
  window.clearInterval(reloj);
  reloj = undefined;
  detenerSse?.();
  detenerSse = null;
  cocinaEnVivo.value = false;
}
onActivated(() => {
  iniciarActualizacion();
  void cargarTurnoCaja();
});
onDeactivated(pausar);
onUnmounted(pausar);
const saldos = computed(() => {
  const datos = cocina.value;
  const mapa = new Map<number, string>();
  if (datos) {
    const existenciasProyectadas = existenciasConCarrito(
      datos.composicion,
      datos.existencias,
      reserva.value.length ? [] : carrito.value,
    );
    for (const id of new Set(datos.composicion.map(c => c.id_variante_producto))) {
      const saldo = disponibilidad(datos.composicion, existenciasProyectadas, id);
      if (!saldo) continue;
      mapa.set(id, saldo.listas + saldo.espera === 0 ? 'Sin piezas libres' :
        `${saldo.listas} listas · ${saldo.espera} en espera`);
    }
  }
  return mapa;
});
const necesitaConfirmar = computed(() => carrito.value.some(i =>
  cocina.value?.composicion.some(c => c.id_variante_producto === i.idVariante &&
    cocina.value?.existencias.some(e => e.id_producto === c.id_producto && !e.lista && !e.tamano)),
));
const reservaEnEspera = ref<null | Pendiente[]>(null);
function aplicarReserva(lineas: Pendiente[]) {
  const datos = lineas[0]!;
  reserva.value = lineas;
  nombreReferencia.value = datos.nombre_referencia;
  canal.value = datos.canal;
  paraLlevar.value = datos.para_llevar;
  panelAbierto.value = null;
}
function retomar(lineas: Pendiente[]) {
  if (carrito.value.length || reserva.value.length) {
    panelAbierto.value = null;
    reservaEnEspera.value = lineas;
    return;
  }
  aplicarReserva(lineas);
}
function confirmarRetomarReserva() {
  const pendiente = reservaEnEspera.value;
  reservaEnEspera.value = null;
  if (!pendiente) return;
  nuevaVenta();
  aplicarReserva(pendiente);
}
function volverAlPedidoActual() {
  reservaEnEspera.value = null;
  panelAbierto.value = null;
}

/* ---------- Carta (productos con variantes) ---------- */

const productos = ref<api.Producto[]>([]);
const cargandoCarta = ref(false);
const categorias = ref<api.Categoria[]>([]);
const errorCarta = ref(false);
let versionCarta = 0;
const TIPOS_VENDIBLES = new Set(['COMBO', 'EXTRA', 'PLATO', 'PRODUCTO']);

async function todosLosProductos(sucursal: number): Promise<api.Producto[]> {
  const todos: api.Producto[] = [];
  const primera = await api.listarProductos({
    idSucursal: sucursal,
    pagina: 0,
    tamano: 100,
  });
  if (!primera) return todos;
  todos.push(...primera.contenido);
  for (const pagina of paginasSiguientes(primera.pagina, primera.totalPaginas)) {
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

async function cargarCarta() {
  if (sesion.idSucursal === null) return;
  cargandoCarta.value = true;
  errorCarta.value = false;
  const version = ++versionCarta;
  const sucursal = sesion.idSucursal;
  const [todos, grupos] = await Promise.all([
    intentar(() => todosLosProductos(sucursal)),
    intentar(() => api.listarCategorias(sucursal)),
  ]);
  if (sucursal !== sesion.idSucursal || version !== versionCarta) return;
  errorCarta.value = !todos;
  categorias.value = grupos ?? [];
  insumos.value = (todos ?? []).filter(p => p.tipo === 'INSUMO' && p.activo && !p.archivado);
  productos.value = (todos ?? []).filter(
    (p) => p.activo && !p.archivado && TIPOS_VENDIBLES.has(p.tipo),
  );
  cargandoCarta.value = false;
}

async function alternarAgotado(producto: api.Producto) {
  const sucursal = sesion.idSucursal;
  if (!puedeEditarMenu.value || sucursal === null || edicionBloqueada.value) return;
  const nuevoEstado = !producto.agotado;
  const ok = await intentar(() =>
    api.cambiarAgotadoProducto(
      producto.idProducto,
      sucursal,
      nuevoEstado,
      nuevoEstado ? 'Marcado desde Ventas' : 'Restituido desde Ventas',
    ),
  );
  if (ok && sucursal === sesion.idSucursal) {
    notificarVenta(
      nuevoEstado
        ? `«${producto.nombre}» marcado como agotado`
        : `«${producto.nombre}» disponible nuevamente`,
    );
    await cargarCarta();
  }
}

/* ---------- Pedido en curso ---------- */

interface Item {
  cantidad: number;
  idProducto: number;
  idVariante: number;
  nombre: string;
  precio: number;
}

const canal = ref<ventas.CanalVenta>('SALON');
const carrito = ref<Item[]>([]);
const pedido = ref<null | ventas.Pedido>(null);
const guardandoPedido = ref(false);
const pedidoActualizado = ref(false);
const errorPedido = ref('');
const confirmarNuevaVenta = ref(false);
const panelPedido = ref<HTMLElement>();
const altoPanelPedido = ref<string>();
let observadorPedido: ResizeObserver | undefined;
let cuadroAjustePedido: number | undefined;
let midiendoPedido = false;

function ajustarAltoPedido() {
  if (!pestanaActiva.value || cuadroAjustePedido !== undefined) return;
  cuadroAjustePedido = window.requestAnimationFrame(() => {
    cuadroAjustePedido = undefined;
    const panel = panelPedido.value;
    if (!panel || (panel.parentElement?.clientWidth ?? 0) < 896) {
      altoPanelPedido.value = undefined;
      return;
    }
    const alturaVisible = window.visualViewport?.height ?? window.innerHeight;
    const distanciaSuperior = Math.max(0, panel.getBoundingClientRect().top);
    altoPanelPedido.value = `${Math.max(0, Math.floor(alturaVisible - distanciaSuperior - 16))}px`;
  });
}
function observarPedido() {
  observadorPedido?.disconnect();
  if (panelPedido.value && typeof ResizeObserver !== 'undefined') {
    observadorPedido = new ResizeObserver(ajustarAltoPedido);
    observadorPedido.observe(panelPedido.value.closest('.ventas') ?? panelPedido.value);
  }
  ajustarAltoPedido();
}
function iniciarMedicionPedido() {
  if (midiendoPedido) return;
  midiendoPedido = true;
  window.addEventListener('resize', ajustarAltoPedido);
  window.addEventListener('scroll', ajustarAltoPedido, { capture: true, passive: true });
  window.visualViewport?.addEventListener('resize', ajustarAltoPedido);
  observarPedido();
}
function detenerMedicionPedido() {
  midiendoPedido = false;
  observadorPedido?.disconnect();
  window.removeEventListener('resize', ajustarAltoPedido);
  window.removeEventListener('scroll', ajustarAltoPedido, true);
  window.visualViewport?.removeEventListener('resize', ajustarAltoPedido);
  if (cuadroAjustePedido !== undefined) window.cancelAnimationFrame(cuadroAjustePedido);
  cuadroAjustePedido = undefined;
}
watch(panelPedido, observarPedido);
onMounted(iniciarMedicionPedido);
onActivated(iniciarMedicionPedido);
onDeactivated(detenerMedicionPedido);
onUnmounted(detenerMedicionPedido);
const mostrarOtrasAcciones = ref(false);
const mostrarDevolucion = ref(false);
const operandoPedido = computed(() => guardandoPedido.value || reservando.value || cobrando.value || registrandoConsumo.value);
const edicionBloqueada = computed(() => operandoPedido.value || modalCobro.value || modalInterno.value);
const cantidadesCarrito = computed(() => new Map(carrito.value.map((item) => [item.idVariante, item.cantidad])));
const cantidadArticulos = computed(() => carrito.value.reduce((cantidad, item) => cantidad + item.cantidad, 0));
const totalVisible = computed(() => pedido.value && pedidoActualizado.value ? pedido.value.importeTotal : total.value);
let intentoPedido = { clave: '', datos: '' };
function cambiarCantidad(item: Item, valor: null | number | string) {
  if (edicionBloqueada.value) return;
  const cantidad = Number(valor);
  if (!Number.isSafeInteger(cantidad) || cantidad < 1) return;
  item.cantidad = cantidad;
  pedidoActualizado.value = false;
  errorPedido.value = '';
}
function solicitarNuevaVenta() {
  if (edicionBloqueada.value) return;
  if (carrito.value.length || reserva.value.length || pedido.value) confirmarNuevaVenta.value = true;
  else nuevaVenta();
}
async function prepararCobro() {
  if (edicionBloqueada.value || !puedeCobrar.value || !carrito.value.length) return;
  const sucursal = sesion.idSucursal;
  const orden = pedido.value && pedidoActualizado.value ? pedido.value : await guardarPedido(false);
  if (orden && sesion.idSucursal === sucursal && pestanaActiva.value) abrirCobro();
}

function precioVariante(variante: api.Variante) {
  return canal.value === 'SALON'
    ? variante.precioSalon
    : variante.precioDelivery;
}

function agregar(producto: api.Producto, variante: api.Variante) {
  if (edicionBloqueada.value || !puedeCobrar.value || variante.agotado || !variante.activa) return;
  const precio = precioVariante(variante);
  if (precio === null || precio === undefined) {
    avisar(
      `«${producto.nombre} · ${variante.nombre}» no tiene precio para ${canal.value === 'SALON' ? 'salón' : 'delivery'}.`,
    );
    return;
  }
  const existente = carrito.value.find(
    (i) => i.idVariante === variante.idVarianteProducto,
  );
  if (existente) {
    existente.cantidad += 1;
  } else {
    carrito.value.push({
      cantidad: 1,
      idProducto: producto.idProducto,
      idVariante: variante.idVarianteProducto,
      nombre: `${producto.nombre} · ${variante.nombre}`,
      precio,
    });
  }
  pedidoActualizado.value = false;
  errorPedido.value = '';
}

function quitar(item: Item) {
  if (edicionBloqueada.value) return;
  carrito.value = carrito.value.filter((i) => i !== item);
  pedidoActualizado.value = false;
  errorPedido.value = '';
}

const reservando = ref(false);
let intentoReserva = {clave:'',datos:''};
const piezasCarrito = computed(() => {
  const agrupadas = new Map<string, {cantidad:number;idProducto:number;tamano:string}>();
  for (const item of carrito.value) {
    const componentes = cocina.value?.composicion.filter(c => c.id_variante_producto === item.idVariante);
    if (!componentes?.length) return [];
    for (const c of componentes) {
      const clave = `${c.id_producto}|${c.tamano}`;
      const cantidad = (agrupadas.get(clave)?.cantidad ?? 0) + c.cantidad * item.cantidad;
      agrupadas.set(clave,{cantidad,idProducto:c.id_producto,tamano:c.tamano});
    }
  }
  return Array.from(agrupadas.values());
});
async function reservarCarrito() {
  const id = sesion.idSucursal;
  if (!sesion.tiene('cocina.despachar') || guardandoPedido.value || cobrando.value) return;
  if (!piezasCarrito.value.length || reservando.value || id === null || pedido.value || reserva.value.length) return;
  const body = {
    canal:canal.value, nombre:nombreReferencia.value.trim(),
    paraLlevar:canal.value === 'SALON' && paraLlevar.value, piezas:piezasCarrito.value,
  };
  const datos = JSON.stringify([id,body]);
  if (datos !== intentoReserva.datos) intentoReserva = {clave:nuevaClaveIdempotencia(),datos};
  reservando.value = true;
  const resultado = await intentar(() => registrarCocina(id,'reserva',body,intentoReserva.clave));
  reservando.value = false;
  if (!resultado || id !== sesion.idSucursal) return;
  intentoReserva.datos = '';
  nuevaVenta();
  abrirPanel('pendientes');
  notificarVenta(`Reserva #${resultado.idDespacho} sin cobro`);
}
const total = computed(() =>
  carrito.value.reduce((suma, i) => suma + i.cantidad * i.precio, 0),
);

async function guardarPedido(mostrarAviso = true) {
  if (!carrito.value.length || sesion.idSucursal === null || operandoPedido.value || !puedeCobrar.value) return;
  const sucursal = sesion.idSucursal;
  const idPedido = pedido.value?.idPedido;
  const lineas = carrito.value.map((i) => ({ cantidad: i.cantidad, idProducto: i.idProducto, idVarianteProducto: i.idVariante }));
  const datos = JSON.stringify([sucursal, idPedido, canal.value, lineas]);
  if (intentoPedido.datos !== datos) intentoPedido = { clave: nuevaClaveIdempotencia(), datos };
  guardandoPedido.value = true;
  errorPedido.value = '';
  try {
    const res = await intentar(() => idPedido
      ? ventas.editarPedido(sucursal, idPedido, lineas, intentoPedido.clave)
      : ventas.crearPedido(sucursal, canal.value, lineas, intentoPedido.clave));
    if (sucursal !== sesion.idSucursal) return;
    if (!res) {
      errorPedido.value = 'No se pudo confirmar el pedido. Conservamos los artículos; puedes reintentar.';
      return;
    }
    pedido.value = res;
    pedidoActualizado.value = true;
    intentoPedido = { clave: '', datos: '' };
    if (mostrarAviso) notificarVenta(`Pedido #${res.idPedido} guardado`);
    return res;
  } finally { guardandoPedido.value = false; }
}

function nuevaVenta() {
  reserva.value = [];
  nombreReferencia.value = '';
  paraLlevar.value = false;
  tamanoConfirmado.value = false;
  carrito.value = [];
  pedido.value = null;
  pedidoActualizado.value = false;
  errorPedido.value = '';
  intentoPedido = { clave: '', datos: '' };
  mostrarOtrasAcciones.value = false;
  cobroSinConfirmar.value = false;
  correccion.value = null;
  intento = { clave: '', datos: '' };
}

/* ---------- Cobro ---------- */

const modalCobro = ref(false);
const cobrando = ref(false);
const ventaCobrada = ref<null | ventas.Venta>(null);
const correccion = ref<null | ventas.Venta>(null);
const motivo = ref('');
const metodo = ref<'MIXTO' | ventas.MetodoPago>('EFECTIVO');
const metodosDisponibles = computed<('MIXTO' | ventas.MetodoPago)[]>(() =>
  correccion.value ? ['EFECTIVO', 'QR'] : ['EFECTIVO', 'QR', 'MIXTO'],
);
const recibido = ref<null | number>(null);
const parteQr = ref<null | number>(null);
const confirmado = ref(false);
const cobroSinConfirmar = ref(false);
const cobroInicial = ref('');
const estadoCobro = computed(() => JSON.stringify([metodo.value, recibido.value, parteQr.value, confirmado.value, motivo.value, tamanoConfirmado.value]));
const consumoInicial = ref('');
function abrirConsumoCarrito() {
  consumoInicial.value = JSON.stringify(interno);
  modalInterno.value = true;
}
const ayudaCobro = computed(() => {
  if (correccion.value && !motivo.value.trim()) return 'Indica el motivo de la corrección.';
  if (metodo.value === 'MIXTO' && !(Number(parteQr.value) > 0 && Number(parteQr.value) < importe.value)) return 'Indica la parte que se pagó por QR.';
  if (metodo.value !== 'QR' && recibido.value === null) return 'Introduce cuánto efectivo recibiste o pulsa Exacto.';
  if (metodo.value !== 'QR' && calculo.value.cambio < 0) return 'El efectivo recibido todavía no cubre el importe.';
  if (metodo.value !== 'EFECTIVO' && !confirmado.value) return 'Confirma que verificaste el ingreso por QR.';
  if (!correccion.value && necesitaConfirmar.value && !tamanoConfirmado.value) return 'Confirma con cocina los tamaños pendientes.';
  return 'Revisa los importes antes de confirmar.';
});
const importe = computed(() => Number(correccion.value?.importeTotal ?? pedido.value?.importeTotal ?? 0));
const calculo = computed(() => calcularCobro(importe.value, metodo.value, parteQr.value, recibido.value));
const listo = computed(() => calculo.value.valido && (correccion.value ? sesion.tiene('ventas.corregir_pago') : puedeCobrar.value) &&
  (!!correccion.value || !necesitaConfirmar.value || tamanoConfirmado.value) &&
  (metodo.value === 'EFECTIVO' || confirmado.value) &&
  (!correccion.value || (motivo.value.trim() && !mismoMetodo(metodo.value))));
const turno = ref<ventas.VentaTurno[]>([]);
const filtroOrden = ref('');
const cargandoTurno = ref(false);
const errorTurno = ref(false);
let versionTurno = 0;
const ventasVisibles = computed(() => turno.value.filter(
  (venta) => String(venta.numeroOrden).includes(filtroOrden.value.trim()),
));
const ficha = ref('');
const tipoFicha = ref<'comprobante' | 'reserva'>('comprobante');
let intento = { clave: '', datos: '' };

function mismoMetodo(tipo: string) {
  return correccion.value?.pagos.length === 1 && correccion.value.pagos[0]?.metodo === tipo;
}

function abrirCobro(venta: null | ventas.Venta = null) {
  if (operandoPedido.value) return;
  if (venta ? !sesion.tiene('ventas.corregir_pago') : !puedeCobrar.value) return;
  if (!venta && cobroSinConfirmar.value && pedido.value) {
    modalCobro.value = true;
    return;
  }
  if (operandoPedido.value || (!venta && (!pedido.value || !pedidoActualizado.value))) return;
  tamanoConfirmado.value = false;
  correccion.value = venta;
  metodo.value = mismoMetodo('EFECTIVO') ? 'QR' : 'EFECTIVO';
  motivo.value = '';
  recibido.value = null;
  parteQr.value = null;
  confirmado.value = false;
  cobroSinConfirmar.value = false;
  modalCobro.value = true;
  void nextTick(() => { cobroInicial.value = estadoCobro.value; });
}

watch([metodo, parteQr], () => {
  recibido.value = null;
  confirmado.value = false;
});

async function cargarTurno() {
  const sucursal = sesion.idSucursal;
  if (sucursal === null || !sesion.tiene('ventas.consultar')) return;
  const version = ++versionTurno;
  cargandoTurno.value = true;
  const datos = await intentar(() => ventas.ventasTurno(sucursal));
  if (sucursal !== sesion.idSucursal || version !== versionTurno) return;
  cargandoTurno.value = false;
  errorTurno.value = !datos;
  turno.value = datos ?? [];
  if (ventaConsultada.value && !modalCobro.value && !mostrarDevolucion.value) {
    await buscarVenta(ventaConsultada.value.idVenta);
  }
}

async function verFicha(id: number) {
  const sucursal = requerir(sesion.idSucursal);
  const texto = await intentar(() => ventas.comprobanteVenta(sucursal, id));
  if (sucursal === sesion.idSucursal && texto) {
    tipoFicha.value = 'comprobante';
    ficha.value = texto;
  }
}
function verFichaReserva(texto: string) {
  tipoFicha.value = 'reserva';
  ficha.value = texto;
}

function enfocarCarta() {
  document.getElementById('carta-venta')?.scrollIntoView({ block: 'start' });
  document.querySelector<HTMLInputElement>('[aria-label="Buscar en la carta"]')?.focus({ preventScroll: true });
}
function revisarCobroPendiente() {
  modalCobro.value = false;
  abrirPanel('consulta');
}
function verPedido() {
  document.querySelector('#pedido-actual')?.scrollIntoView({ block: 'start' });
}

function imprimir() {
  window.print();
}

async function cobrar() {
  const sucursal = sesion.idSucursal;
  const venta = correccion.value;
  const orden = venta ? null : pedido.value;
  if (cobrando.value || !listo.value || sucursal === null || (!venta && !orden)) return;
  const { efectivo, qr } = calculo.value;
  const dinero = efectivo > 0 ? recibido.value ?? undefined : undefined;
  const pagos: { metodo: ventas.MetodoPago; monto: number; qrConfirmado?: boolean }[] = [];
  if (efectivo > 0) pagos.push({ metodo: 'EFECTIVO', monto: efectivo });
  if (qr > 0) pagos.push({ metodo: 'QR', monto: qr, qrConfirmado: true });
  const despacho = {
    idDespacho: reserva.value[0]?.id_despacho,
    nombreReferencia: nombreReferencia.value.trim(),
    paraLlevar: canal.value === 'SALON' && paraLlevar.value,
    tamanoConfirmado: tamanoConfirmado.value,
  };
  const datos = JSON.stringify([sucursal, venta ? null : despacho, venta?.idVenta, venta?.revisionPago, orden?.idPedido, pagos, dinero, motivo.value.trim()]);
  if (intento.datos !== datos) intento = { clave: nuevaClaveIdempotencia(), datos };
  cobrando.value = true;
  try {
    const res = await intentar(() => venta
      ? ventas.corregirPago(sucursal, venta.idVenta, {
          efectivoRecibido: dinero, metodo: qr > 0 ? 'QR' : 'EFECTIVO',
          motivo: motivo.value.trim(), qrConfirmado: confirmado.value, revisionPago: venta.revisionPago,
        }, intento.clave)
      : ventas.cobrarPedido(sucursal, requerir(orden).idPedido, pagos, dinero, intento.clave, despacho));
    if (sucursal !== sesion.idSucursal) return;
    if (!res) {
      cobroSinConfirmar.value = true;
      void cargarTurnoCaja();
      return;
    }
    cobroSinConfirmar.value = false;
    modalCobro.value = false;
    if (venta) {
      ventaConsultada.value = res;
      if (ventaCobrada.value?.idVenta === res.idVenta) ventaCobrada.value = res;
      confirmacionPendiente = 'Pago corregido y caja actualizada';
    } else {
      ventaCobrada.value = res;
      nuevaVenta();
      void actualizarCocina();
      void cargarTurnoCaja();
      confirmacionPendiente = `Orden #${res.numeroOrden} cobrada`;
    }
  } finally {
    cobrando.value = false;
  }
}

/* ---------- Consulta y devolución ---------- */

const idVentaBuscada = ref<number | undefined>(undefined);
const ventaConsultada = ref<null | ventas.Venta>(null);
const buscandoVenta = ref(false);
const devolucion = reactive({
  motivo: '',
  cantidades: {} as Record<number, null | number>,
  condicion: 'CERRADO' as string,
});
const devolviendo = ref(false);

async function buscarVenta(id = idVentaBuscada.value) {
  const sucursal = sesion.idSucursal;
  if (!id || sucursal === null) return;
  idVentaBuscada.value = id;
  ventaConsultada.value = null;
  buscandoVenta.value = true;
  const venta = await intentar(() => ventas.obtenerVenta(sucursal, id));
  if (sucursal !== sesion.idSucursal || id !== idVentaBuscada.value) return;
  buscandoVenta.value = false;
  ventaConsultada.value = venta ?? null;
  devolucion.cantidades = {};
  mostrarDevolucion.value = false;
}

watch(() => sesion.idSucursal, () => {
  nuevaVenta();
  ventaCobrada.value = null;
  intento = { clave: '', datos: '' };
  ventaConsultada.value = null;
  correccion.value = null;
  idVentaBuscada.value = undefined;
  modalCobro.value = false;
  modalInterno.value = false;
  turno.value = [];
  turnoCaja.value = null;
  modalAbrirCaja.value = false;
  modalGastoCaja.value = false;
  panelAbierto.value = null;
  panelesMontados.cocina = false;
  panelesMontados.consulta = false;
  panelesMontados.consumo = false;
  panelesMontados.pendientes = false;
  reservaEnEspera.value = null;
  ficha.value = '';
  productos.value = [];
  categorias.value = [];
  confirmarNuevaVenta.value = false;
  confirmacionPendiente = '';
  cocina.value = undefined;
  consulta += 1;
  ultimaConsultaCocina.value = null;
  actualizandoCocina.value = false;
  desactualizada.value = false;
  insumos.value = [];
  buscandoVenta.value = false;
  errorTurno.value = false;
  cargandoTurno.value = false;
  void actualizarCocina();
  if (pestanaActiva.value) conectarSseCocina();
  void cargarCarta();
  void cargarTurnoCaja();
});

watch(pestanaActiva, (activa) => {
  if (activa && !modalCobro.value && !modalInterno.value) alCerrarDialogo();
});

let intentoDevolucion = { clave: '', datos: '' };
async function devolver() {
  if (!ventaConsultada.value || sesion.idSucursal === null || devolviendo.value || !puedeDevolver.value) return;
  const sucursal = sesion.idSucursal;
  const lineas = ventaConsultada.value.lineas
    .map((l) => ({
      cantidad: Number(devolucion.cantidades[l.idVarianteProducto] ?? 0),
      condicion: devolucion.condicion,
      idProducto: l.idProducto,
      idVarianteProducto: l.idVarianteProducto,
    }))
    .filter((l) => l.cantidad > 0);
  if (lineas.length === 0) {
    avisar('Indique la cantidad a devolver de al menos una línea.');
    return;
  }
  if (!devolucion.motivo.trim()) {
    avisar('Indique el motivo de la devolución.');
    return;
  }
  const cuerpo = {
    lineas,
    motivo: devolucion.motivo.trim(),
  };
  const datos = JSON.stringify([sucursal, ventaConsultada.value.idVenta, cuerpo]);
  if (intentoDevolucion.datos !== datos) {
    intentoDevolucion = { clave: nuevaClaveIdempotencia(), datos };
  }
  devolviendo.value = true;
  const res = await intentar(() =>
    ventas.devolverVenta(
      requerir(sesion.idSucursal),
      requerir(ventaConsultada.value).idVenta,
      cuerpo,
      intentoDevolucion.clave,
    ),
  );
  devolviendo.value = false;
  if (res && sucursal === sesion.idSucursal) {
    intentoDevolucion = { clave: '', datos: '' };
    notificarVenta(
      `Devolución #${res.idDevolucion} registrada por ${formatearMonto(res.importeTotal)}`,
    );
    devolucion.motivo = '';
    void cargarTurnoCaja();
    await buscarVenta();
  }
}

const columnasLineas = computed<TableColumnsType<ventas.Linea>>(() => [
  { dataIndex: 'producto', key: 'producto', title: 'Producto' },
  { dataIndex: 'variante', key: 'variante', title: 'Variante' },
  { dataIndex: 'cantidad', key: 'cantidad', title: 'Cantidad', width: 100 },
  { key: 'precio', title: 'Precio', width: 120 },
  { key: 'importe', title: 'Importe', width: 120 },
  ...(puedeDevolver.value && mostrarDevolucion.value ? [{ key: 'devolver', title: 'Devolver', width: 140 }] : []),
]);

/* ---------- Consumo interno ---------- */

const modalInterno = ref(false);
const interno = reactive({beneficiario:'Dueño',motivo:'',tipo:'DUENO' as ventas.TipoConsumo});
let intentoInterno = { clave: '', datos: '' };
async function consumirCarrito() {
  const id = sesion.idSucursal;
  if (!puedeConsumo.value || !carrito.value.length || registrandoConsumo.value || id === null || reserva.value.length || pedido.value) return;
  if (!interno.beneficiario.trim() || !interno.motivo.trim()) {
    avisar('Indica el beneficiario y el motivo.');
    return;
  }
  const lineas = carrito.value.map(i => ({
    ...interno, cantidad:i.cantidad, idProducto:i.idProducto, idVarianteProducto:i.idVariante,
  }));
  const datos = JSON.stringify([id,lineas]);
  if (intentoInterno.datos !== datos) intentoInterno = { clave:nuevaClaveIdempotencia(),datos };
  registrandoConsumo.value = true;
  const respuesta = await intentar(() => ventas.consumoPedido(id,lineas,intentoInterno.clave));
  registrandoConsumo.value = false;
  if (!respuesta || id !== sesion.idSucursal) return;
  intentoInterno.datos = '';
  modalInterno.value = false;
  nuevaVenta();
  interno.motivo = '';
  void actualizarCocina();
  confirmacionPendiente = 'Consumo registrado sin ingreso de dinero';
}

const consumo = reactive({
  beneficiario: '',
  cantidad: 1,
  idProducto: undefined as number | undefined,
  idVariante: undefined as number | undefined,
  motivo: '',
  tipo: 'PERSONAL' as ventas.TipoConsumo,
});
const registrandoConsumo = ref(false);
let intentoConsumo = { clave: '', datos: '' };
watch(() => consumo.tipo, tipo => {
  consumo.beneficiario = tipo === 'DUENO' ? 'Dueño' : '';
  consumo.idProducto = undefined;
  consumo.idVariante = undefined;
});

const variantesConsumo = computed(() => {
  const producto = productos.value.find(
    (p) => p.idProducto === consumo.idProducto,
  );
  return producto?.variantes ?? [];
});

async function registrarConsumo() {
  if (
    !puedeConsumo.value ||
    !consumo.idProducto ||
    (consumo.tipo !== 'INSUMO' && !consumo.idVariante) ||
    !consumo.motivo.trim() ||
    sesion.idSucursal === null
  ) {
    avisar('Complete producto, variante y motivo.');
    return;
  }
  if (registrandoConsumo.value) return;
  const sucursalConsumo = sesion.idSucursal;
  const datos = JSON.stringify([sucursalConsumo, consumo]);
  if (intentoConsumo.datos !== datos) intentoConsumo = {clave:nuevaClaveIdempotencia(),datos};
  registrandoConsumo.value = true;
  const res = await intentar(() =>
    ventas.registrarConsumoInterno(requerir(sesion.idSucursal), {
      beneficiario: consumo.beneficiario.trim() || undefined,
      cantidad: Number(consumo.cantidad),
      idProducto: requerir(consumo.idProducto),
      idVarianteProducto: consumo.idVariante,
      motivo: consumo.motivo.trim(),
      tipo: consumo.tipo,
    }, intentoConsumo.clave),
  );
  registrandoConsumo.value = false;
  if (res && sucursalConsumo === sesion.idSucursal) {
    intentoConsumo.datos = '';
    void actualizarCocina();
    notificarVenta('Consumo interno registrado');
    consumo.motivo = '';
    consumo.beneficiario = consumo.tipo === 'DUENO' ? 'Dueño' : '';
  }
}

onMounted(() => {
  iniciarActualizacion();
  void cargarCarta();
  void cargarTurnoCaja();
});
</script>


<template>
  <div class="ventas space-y-3">
    <div class="barra-operacion-ventas">
      <div class="accesos-drawer" role="group" aria-label="Paneles rápidos del punto de venta">
        <button
          v-if="accesoCocina"
          type="button"
          class="chip-panel"
          :class="{ activo: panelAbierto === 'pendientes' }"
          :disabled="operandoPedido"
          @click="abrirPanel('pendientes')"
        >
          <IconifyIcon icon="lucide:clipboard-list" class="size-4 shrink-0 text-primary" aria-hidden="true" />
          <span>Pendientes</span>
          <span class="contador-pendientes">{{ cuenta }}</span>
        </button>

        <button
          v-if="accesoCocina"
          type="button"
          class="chip-panel marcador-cocina"
          :class="{ activo: panelAbierto === 'cocina', 'con-alerta': desactualizada || resumenCocina.revisiones > 0 }"
          :disabled="operandoPedido"
          :title="tieneTandasCocina ? 'Abrir cocina en vivo' : 'Abrir cocina en vivo (sin tandas registradas)'"
          @click="abrirPanel('cocina')"
        >
          <IconifyIcon icon="lucide:chef-hat" class="size-4 shrink-0 text-primary" aria-hidden="true" />
          <template v-if="tieneTandasCocina">
            <span class="text-success font-semibold">{{ resumenCocina.listas }} listas</span>
            <span class="text-muted-foreground">·</span>
            <span>{{ resumenCocina.preparando }} prep.</span>
            <template v-if="resumenCocina.apartadas > 0">
              <span class="text-muted-foreground">·</span>
              <span class="text-muted-foreground">{{ resumenCocina.apartadas }} apart.</span>
            </template>
          </template>
          <span v-else>Cocina</span>
          <Tag v-if="resumenCocina.revisiones > 0" color="orange" class="!m-0">
            {{ resumenCocina.revisiones }} rev.
          </Tag>
          <IconifyIcon
            v-else-if="desactualizada"
            icon="lucide:triangle-alert"
            class="size-4 shrink-0 text-warning"
            aria-hidden="true"
          />
        </button>

        <button
          type="button"
          class="chip-panel"
          :class="{ activo: panelAbierto === 'consulta' }"
          :disabled="panelOcupado"
          @click="abrirPanel('consulta')"
        >
          <IconifyIcon icon="lucide:history" class="size-4 shrink-0 text-primary" aria-hidden="true" />
          <span>Historial</span>
          <span v-if="tieneBorradorDevolucion" class="punto-borrador" title="Devolución en curso guardada" aria-label="Devolución en curso guardada" />
        </button>

        <button
          v-if="puedeConsumo"
          type="button"
          class="chip-panel"
          :class="{ activo: panelAbierto === 'consumo' }"
          :disabled="panelOcupado"
          @click="abrirPanel('consumo')"
        >
          <IconifyIcon icon="lucide:utensils" class="size-4 shrink-0 text-primary" aria-hidden="true" />
          <span>Consumo</span>
          <span v-if="tieneBorradorConsumo" class="punto-borrador" title="Borrador de consumo guardado" aria-label="Borrador de consumo guardado" />
        </button>
      </div>

      <div v-if="puedeVerTurnoCaja || accesoCocina" class="estado-operacion" role="status">
        <div v-if="puedeVerTurnoCaja" class="estado-caja">
          <template v-if="cargandoTurnoCaja && !turnoCaja">
            <span class="text-xs text-muted-foreground">Consultando caja…</span>
          </template>
          <template v-else-if="sesionCajaAbierta">
            <Tag color="green" class="!m-0">
              Turno #{{ sesionCajaAbierta.idSesion }}
              <template v-if="esMiCaja && sesionCajaAbierta.efectivoEsperado !== null">
                · {{ formatearMonto(sesionCajaAbierta.efectivoEsperado) }}
              </template>
            </Tag>
            <span v-if="!esMiCaja" class="text-xs text-muted-foreground">Otro cajero</span>
          </template>
          <template v-else>
            <Tag color="orange" class="!m-0">Caja cerrada</Tag>
          </template>
          <Button
            v-if="!sesionCajaAbierta && puedeAbrirCaja"
            type="primary"
            size="small"
            @click="modalAbrirCaja = true"
          >
            Abrir caja
          </Button>
          <Button
            v-if="sesionCajaAbierta && esMiCaja && puedeRegistrarGasto"
            size="small"
            @click="modalGastoCaja = true"
          >
            Gasto
          </Button>
        </div>

        <Button
          size="small"
          :loading="cargandoTurnoCaja || actualizandoCocina"
          aria-label="Actualizar turno y cocina"
          title="Actualizar turno y cocina"
          @click="actualizarEstadoRapido"
        >
          <template #icon><IconifyIcon icon="lucide:refresh-cw" /></template>
        </Button>
      </div>
    </div>
    <Teleport to="body"><pre v-if="pestanaActiva && ficha" id="ficha-cliente">{{ ficha }}</pre></Teleport>
    <Alert v-if="desactualizada && accesoCocina" type="warning" show-icon message="La disponibilidad de cocina no está actualizada." description="Consulta a cocina antes de confirmar piezas disponibles.">
      <template #action><Button size="small" :loading="actualizandoCocina" :disabled="actualizandoCocina" @click="actualizarCocina">Actualizar</Button></template>
    </Alert>
    <Alert v-if="reserva.length" type="info" show-icon :message="`Cobrar reserva #${reserva[0]?.id_despacho} · ${nombreReferencia || 'Sin nombre'}`" :description="`Selecciona las variantes de ${reserva.map(p => `${p.cantidad} × ${p.nombre} ${p.tamano}`).join(', ')}. Las piezas ya están apartadas.`" />
    <div class="venta-pos">
      <CartaVenta id="carta-venta" v-model:canal="canal" :key="sesion.idSucursal ?? 0" :productos="productos" :categorias="categorias" :cantidades="cantidadesCarrito" :cargando="cargandoCarta" :error="errorCarta" :deshabilitado="edicionBloqueada" :puede-agregar="puedeCobrar" :puede-editar-menu="puedeEditarMenu" :saldos="saldos" :reserva="!!reserva.length" :tiene-pedido="!!carrito.length || !!pedido || !!reserva.length" @agregar="agregar" @alternar-agotado="alternarAgotado" @actualizar="cargarCarta" />
      <aside id="pedido-actual" ref="panelPedido" class="panel-pedido" :style="{ '--alto-pedido': altoPanelPedido }" aria-label="Pedido actual">
        <Card class="tarjeta-pedido">
          <template #title><div class="flex items-center gap-2"><IconifyIcon icon="lucide:shopping-bag" class="size-5 text-primary" aria-hidden="true" /><span>Pedido actual</span><Tag v-if="cantidadArticulos" color="blue">{{ cantidadArticulos }}</Tag></div></template>
          <template #extra><Button size="small" :disabled="edicionBloqueada || (!carrito.length && !reserva.length)" title="Empezar una nueva venta" @click="solicitarNuevaVenta">Nueva venta</Button></template>
          <div class="contenido-pedido">
            <header class="datos-pedido">
              <div class="flex items-end gap-3">
                <label class="grid min-w-0 flex-1 gap-1 text-xs"><span class="font-medium">Nombre o mesa <span class="font-normal text-muted-foreground">· opcional</span></span><Input v-model:value="nombreReferencia" :disabled="edicionBloqueada" :maxlength="60" allow-clear placeholder="Ej.: Mesa 3 o María" /></label>
                <Checkbox v-if="canal === 'SALON'" v-model:checked="paraLlevar" :disabled="edicionBloqueada || !!reserva.length" class="!mb-1 whitespace-nowrap">Para llevar</Checkbox>
                <Tag v-else color="blue" class="!mb-1 !mr-0">Delivery</Tag>
              </div>
              <p v-if="pedido" class="mt-2 text-xs text-muted-foreground">Pedido #{{ pedido.idPedido }} · {{ pedidoActualizado ? 'Guardado' : 'Con cambios por guardar' }}</p>
            </header>
            <div class="zona-articulos-pedido" role="region" aria-label="Artículos del pedido" tabindex="0">
              <Alert v-if="errorPedido" type="error" show-icon :message="errorPedido" class="mb-2" />
              <div v-if="!carrito.length" class="pedido-vacio"><IconifyIcon icon="lucide:shopping-bag" class="size-8 text-primary/50" aria-hidden="true" /><strong>Empieza por la carta</strong><p>Agrega los productos del cliente.</p><Button @click="enfocarCarta">Elegir productos</Button></div>
              <div v-else class="lineas-pedido">
                <article v-for="item in carrito" :key="item.idVariante" class="linea-pedido">
                  <div class="flex items-center justify-between gap-2"><span class="min-w-0 break-words text-sm font-semibold">{{ item.nombre }}</span><button type="button" class="quitar-linea" :disabled="edicionBloqueada" :aria-label="`Quitar ${item.nombre}`" @click="quitar(item)"><IconifyIcon icon="lucide:trash-2" class="size-4" aria-hidden="true" /></button></div>
                  <div class="flex flex-wrap items-center justify-between gap-2">
                    <div class="control-cantidad"><button type="button" :disabled="edicionBloqueada || item.cantidad <= 1" :aria-label="`Restar una unidad de ${item.nombre}`" @click="cambiarCantidad(item, item.cantidad - 1)"><IconifyIcon icon="lucide:minus" class="size-4" aria-hidden="true" /></button><InputNumber :value="item.cantidad" :controls="false" :min="1" :precision="0" :disabled="edicionBloqueada" :aria-label="`Cantidad de ${item.nombre}`" style="width: 48px" @change="valor => cambiarCantidad(item, valor)" /><button type="button" :disabled="edicionBloqueada" :aria-label="`Agregar una unidad de ${item.nombre}`" @click="cambiarCantidad(item, item.cantidad + 1)"><IconifyIcon icon="lucide:plus" class="size-4" aria-hidden="true" /></button></div>
                    <div class="text-right"><strong class="block text-sm">{{ formatearMonto(item.cantidad * item.precio) }}</strong><span class="text-xs text-muted-foreground">{{ formatearMonto(item.precio) }} c/u</span></div>
                  </div>
                </article>
              </div>
            </div>
            <footer class="pie-pedido">
              <div class="total-pedido"><div><span class="text-sm text-muted-foreground" :title="pedidoActualizado ? 'Total confirmado del pedido' : 'El importe definitivo se confirma al preparar el cobro'">{{ pedidoActualizado ? 'Total del pedido' : 'Total estimado' }}</span><p class="text-xs text-muted-foreground">{{ cantidadArticulos }} {{ cantidadArticulos === 1 ? 'artículo' : 'artículos' }}</p></div><strong>{{ formatearMonto(totalVisible) }}</strong></div>
              <Button v-if="puedeCobrar" type="primary" size="large" block class="boton-cobrar" :loading="guardandoPedido" :disabled="!carrito.length || edicionBloqueada" @click="prepararCobro"><template #icon><IconifyIcon icon="lucide:banknote" /></template>{{ guardandoPedido ? 'Preparando cobro…' : `Cobrar · ${formatearMonto(totalVisible)}` }}</Button>
              <Popover v-if="carrito.length" v-model:open="mostrarOtrasAcciones" trigger="click" placement="topRight">
                <template #content><div id="otras-acciones-pedido" class="acciones-secundarias">
                  <Button v-if="puedeCobrar" block :disabled="edicionBloqueada" @click="mostrarOtrasAcciones = false; guardarPedido()">{{ pedido ? 'Actualizar pedido guardado' : 'Guardar pedido sin cobrar' }}</Button>
                  <Button v-if="sesion.tiene('cocina.despachar') && piezasCarrito.length && !pedido && !reserva.length" block :loading="reservando" :disabled="edicionBloqueada" @click="mostrarOtrasAcciones = false; reservarCarrito()">Reservar piezas sin cobrar</Button>
                  <Button v-if="puedeConsumo && !reserva.length && !pedido" block :disabled="edicionBloqueada" @click="mostrarOtrasAcciones = false; abrirConsumoCarrito()">Registrar consumo sin cobro</Button>
                </div></template>
                <button type="button" class="otras-acciones" :aria-expanded="mostrarOtrasAcciones" aria-controls="otras-acciones-pedido"><IconifyIcon icon="lucide:ellipsis" class="size-4" aria-hidden="true" />Otras acciones<IconifyIcon :icon="mostrarOtrasAcciones ? 'lucide:chevron-down' : 'lucide:chevron-up'" class="ml-auto size-4" aria-hidden="true" /></button>
              </Popover>
            </footer>
          </div>
        </Card>
        <div v-if="ventaCobrada" class="ultima-venta">
          <div class="min-w-0 flex-1"><div class="flex items-center gap-2 text-sm font-semibold"><IconifyIcon icon="lucide:circle-check-big" class="size-4 shrink-0" aria-hidden="true" />Orden #{{ ventaCobrada.numeroOrden }} cobrada</div><p class="mt-1 text-xs">{{ formatearMonto(ventaCobrada.importeTotal) }} · {{ ventaCobrada.cambio == null ? 'Pago QR' : `Cambio: ${formatearMonto(ventaCobrada.cambio)}` }}</p></div>
          <Button size="small" aria-label="Ver ficha e imprimir la última venta" @click="verFicha(ventaCobrada.idVenta)"><template #icon><IconifyIcon icon="lucide:printer" /></template>Ficha</Button>
        </div>
      </aside>
      <button v-if="carrito.length" type="button" class="acceso-pedido" @click="verPedido"><span class="flex items-center gap-2"><IconifyIcon icon="lucide:shopping-bag" class="size-5" aria-hidden="true" />Ver pedido · {{ cantidadArticulos }}</span><strong>{{ formatearMonto(totalVisible) }}</strong><IconifyIcon icon="lucide:arrow-right" class="size-5" aria-hidden="true" /></button>
    </div>

    <Drawer
      :open="pestanaActiva && panelAbierto !== null"
      :closable="false"
      :mask-closable="false"
      :keyboard="!panelOcupado"
      :destroy-on-close="false"
      root-class-name="panel-lateral-ventas"
      :width="panelAbierto === 'consumo' ? 'min(720px, 100vw)' : 'min(980px, 100vw)'"
      @close="cerrarPanel"
      @after-open-change="alCambiarAperturaPanel"
    >
      <template #title>
        <div class="flex flex-wrap items-center justify-between gap-3">
          <div class="flex min-w-0 flex-1 items-start gap-3">
            <button
              type="button"
              class="cerrar-panel"
              aria-label="Cerrar"
              title="Cerrar (Esc)"
              :disabled="panelOcupado"
              @click="cerrarPanel"
            >
              <IconifyIcon icon="lucide:x" class="size-5" aria-hidden="true" />
            </button>
            <div class="min-w-0">
              <h2 class="text-base font-semibold">{{ tituloPanel }}</h2>
              <p v-if="subtituloPanel" class="mt-1 text-sm font-normal text-muted-foreground">{{ subtituloPanel }}</p>
            </div>
          </div>
          <div v-if="panelAbierto === 'cocina' || panelAbierto === 'consulta'" class="flex shrink-0 items-center gap-2">
            <Button
              v-if="panelAbierto === 'cocina'"
              class="accion-encabezado-panel"
              :disabled="panelOcupado"
              @click="irACocinaCompleta"
            >
              <template #icon><IconifyIcon icon="lucide:external-link" class="size-4" aria-hidden="true" /></template>
              Abrir pantalla completa
            </Button>
            <Button
              v-else-if="panelAbierto === 'consulta'"
              class="accion-encabezado-panel"
              :loading="cargandoTurno"
              :disabled="panelOcupado"
              @click="cargarTurno"
            >
              <template #icon><IconifyIcon icon="lucide:refresh-cw" class="size-4" aria-hidden="true" /></template>
              Actualizar
            </Button>
          </div>
        </div>
      </template>

      <div ref="cuerpoPanel">
        <div v-if="panelesMontados.pendientes" v-show="panelAbierto === 'pendientes'" :data-panel-activo="panelAbierto === 'pendientes'">
          <CocinaViva
            v-if="cocina && accesoCocina"
            :key="`panel-pendientes-${sesion.idSucursal ?? 0}`"
            :datos="cocina"
            :insumos="insumos"
            :productos="productos"
            :pendientes="true"
            :en-vivo="cocinaEnVivo"
            :actualizando="actualizandoCocina"
            :ultima-consulta="ultimaConsultaCocina"
            :desactualizada="desactualizada"
            @actualizar="actualizarCocina"
            @cobrar="retomar"
            @imprimir="verFichaReserva"
          />
          <div v-else class="estado-vacio">
            <IconifyIcon icon="lucide:chef-hat" class="size-10 text-muted-foreground" aria-hidden="true" />
            <p>Consulta el estado de cocina para continuar.</p>
            <Button :loading="actualizandoCocina" :disabled="actualizandoCocina" @click="actualizarCocina">
              Cargar cocina
            </Button>
          </div>
        </div>

        <div v-if="panelesMontados.cocina" v-show="panelAbierto === 'cocina'" :data-panel-activo="panelAbierto === 'cocina'">
          <CocinaViva
            v-if="cocina && accesoCocina"
            :key="`panel-cocina-${sesion.idSucursal ?? 0}`"
            :datos="cocina"
            :insumos="insumos"
            :productos="productos"
            :pendientes="false"
            :en-vivo="cocinaEnVivo"
            :actualizando="actualizandoCocina"
            :ultima-consulta="ultimaConsultaCocina"
            :desactualizada="desactualizada"
            @actualizar="actualizarCocina"
            @cobrar="retomar"
            @imprimir="verFichaReserva"
          />
          <div v-else class="estado-vacio">
            <IconifyIcon icon="lucide:chef-hat" class="size-10 text-muted-foreground" aria-hidden="true" />
            <p>Consulta el estado de cocina para continuar.</p>
            <Button :loading="actualizandoCocina" :disabled="actualizandoCocina" @click="actualizarCocina">
              Cargar cocina
            </Button>
          </div>
        </div>

        <div v-if="panelesMontados.consulta" v-show="panelAbierto === 'consulta'" :data-panel-activo="panelAbierto === 'consulta'" class="historial-ventas">
          <Card title="Ventas del turno">
            <template #extra><Button :loading="cargandoTurno" aria-label="Actualizar ventas del turno" @click="cargarTurno"><template #icon><IconifyIcon icon="lucide:refresh-cw" /></template></Button></template>
            <div class="space-y-4">
              <Input v-model:value="filtroOrden" allow-clear placeholder="Buscar número de orden…" aria-label="Buscar venta del turno"><template #prefix><IconifyIcon icon="lucide:search" class="text-muted-foreground" /></template></Input>
              <p class="text-xs text-muted-foreground">{{ ventasVisibles.length }} ventas del turno</p>
              <div v-if="cargandoTurno" class="estado-vacio" role="status">Cargando ventas…</div>
              <Alert v-else-if="errorTurno" type="error" message="No se pudieron cargar las ventas." />
              <div v-else-if="!ventasVisibles.length" class="estado-vacio"><p>{{ filtroOrden ? 'No hay órdenes que coincidan.' : 'Aún no hay ventas en este turno.' }}</p><Button v-if="filtroOrden" @click="filtroOrden = ''">Limpiar búsqueda</Button></div>
              <div v-else class="lista-ventas"><button v-for="v in ventasVisibles" :key="v.idVenta" type="button" class="venta-turno" :class="{ seleccionada: ventaConsultada?.idVenta === v.idVenta }" :aria-current="ventaConsultada?.idVenta === v.idVenta ? 'true' : undefined" @click="buscarVenta(v.idVenta)"><span><strong class="block">Orden #{{ v.numeroOrden }}</strong><span class="text-xs text-muted-foreground">{{ formatearFechaHora(v.fechaCobro) }}</span></span><strong class="text-primary">{{ formatearMonto(v.importeTotal) }}</strong><IconifyIcon icon="lucide:chevron-right" class="size-4 text-primary" aria-hidden="true" /></button></div>
              <details class="ayuda-ventas"><summary>Buscar una venta por su identificador</summary><div class="mt-3 flex flex-wrap gap-2"><InputNumber v-model:value="idVentaBuscada" :min="1" :precision="0" aria-label="Identificador de venta" placeholder="ID de venta" style="width: 160px" /><Button @click="buscarVenta()">Buscar venta</Button></div></details>
            </div>
          </Card>
          <Card :title="ventaConsultada ? `Orden #${ventaConsultada.numeroOrden}` : 'Detalle de la venta'" :loading="buscandoVenta">
            <template v-if="ventaConsultada">
              <div class="mb-4 flex flex-wrap items-start justify-between gap-4"><div><strong>{{ ventaConsultada.nombreReferencia || 'Sin nombre de referencia' }}</strong><p class="mt-1 text-sm text-muted-foreground">{{ ventaConsultada.paraLlevar ? 'Para llevar' : ventaConsultada.canal === 'SALON' ? 'Salón' : 'Delivery' }} · {{ formatearFechaHora(ventaConsultada.fechaCobro) }}</p></div><strong class="text-2xl">{{ formatearMonto(ventaConsultada.importeTotal) }}</strong></div>
              <div class="mb-4 flex flex-wrap gap-2"><Tag v-for="p in ventaConsultada.pagos" :key="p.metodo" color="blue">{{ p.metodo }} · {{ formatearMonto(p.monto) }}</Tag><Tag :color="ventaConsultada.cajaAbierta ? 'green' : 'default'">{{ ventaConsultada.cajaAbierta ? 'Caja abierta' : 'Caja cerrada' }}</Tag></div>
              <Table :columns="columnasLineas" :data-source="ventaConsultada.lineas" :pagination="false" :scroll="{ x: 580 }" row-key="idVarianteProducto" size="small">
                <template #bodyCell="{ column, record }">
                  <template v-if="column.key === 'precio'">{{ formatearMonto(record.precioUnitario) }}</template>
                  <template v-else-if="column.key === 'importe'">{{ formatearMonto(record.importeTotal) }}</template>
                  <template v-else-if="column.key === 'devolver' && puedeDevolver"><InputNumber v-model:value="devolucion.cantidades[record.idVarianteProducto]" :min="0" :max="Number(record.cantidad)" :precision="3" :disabled="devolviendo" :aria-label="`Cantidad a devolver de ${record.producto}`" style="width: 100px" /></template>
                </template>
              </Table>
              <div class="mt-4 flex flex-wrap gap-2"><Button @click="verFicha(ventaConsultada.idVenta)"><template #icon><IconifyIcon icon="lucide:printer" /></template>Ficha del cliente</Button><Button v-if="ventaConsultada.cajaAbierta && sesion.tiene('ventas.corregir_pago')" @click="abrirCobro(ventaConsultada)">Corregir pago</Button><Button v-if="puedeDevolver" danger :aria-expanded="mostrarDevolucion" aria-controls="panel-devolucion" @click="mostrarDevolucion = !mostrarDevolucion">{{ mostrarDevolucion ? 'Ocultar devolución' : 'Registrar devolución' }}</Button></div>
              <div v-if="puedeDevolver && mostrarDevolucion" id="panel-devolucion" class="panel-devolucion mt-4 space-y-3">
                <h3 class="font-semibold">Devolver artículos de esta venta</h3><p class="text-sm text-muted-foreground">Indica las cantidades en la tabla y completa los datos de la devolución.</p>
                <label class="grid gap-1.5 text-sm"><span>Estado del producto</span><Select v-model:value="devolucion.condicion" :disabled="devolviendo" :options="[{ label: 'Producto cerrado (repone stock)', value: 'CERRADO' }, { label: 'Producto abierto', value: 'ABIERTO' }, { label: 'Producto preparado', value: 'PREPARADO' }]" /></label>
                <label class="grid gap-1.5 text-sm"><span>Motivo de la devolución *</span><Input v-model:value="devolucion.motivo" :disabled="devolviendo" :maxlength="240" placeholder="Explica por qué se devuelve" /></label><Button danger type="primary" :loading="devolviendo" @click="devolver">Confirmar devolución</Button>
              </div>
            </template>
            <div v-else class="estado-vacio"><IconifyIcon icon="lucide:receipt-text" class="size-10 text-muted-foreground" aria-hidden="true" /><p>Selecciona una venta para consultar sus artículos y pagos.</p></div>
          </Card>
        </div>

        <div v-if="panelesMontados.consumo" v-show="panelAbierto === 'consumo'" :data-panel-activo="panelAbierto === 'consumo'" class="space-y-4">
          <div class="flex items-start gap-3 rounded-lg bg-primary/5 p-4"><IconifyIcon icon="lucide:utensils" class="mt-0.5 size-6 shrink-0 text-primary" aria-hidden="true" /><div><h3 class="font-semibold">Salida de productos sin ingreso de dinero</h3><p class="mt-1 text-sm text-muted-foreground">Si el dueño o el trabajador paga, registra una venta en el Punto de venta.</p></div></div>
          <form id="formulario-consumo-panel" @submit.prevent="registrarConsumo">
            <fieldset :disabled="registrandoConsumo || !puedeConsumo" class="grid min-w-0 gap-4 sm:grid-cols-2">
              <label class="campo-venta"><span>Tipo de consumo *</span><Select v-model:value="consumo.tipo" :options="[{ label: 'Dueño', value: 'DUENO' }, { label: 'Personal', value: 'PERSONAL' }, { label: 'Cortesía', value: 'CORTESIA' }, { label: 'Insumo', value: 'INSUMO' }]" /></label>
              <label class="campo-venta"><span>Producto *</span><Select v-model:value="consumo.idProducto" show-search option-filter-prop="label" placeholder="Buscar producto" :options="(consumo.tipo === 'INSUMO' ? insumos : productos).map(p => ({ label: p.nombre, value: p.idProducto }))" @change="consumo.idVariante = undefined" /></label>
              <label v-if="consumo.tipo !== 'INSUMO'" class="campo-venta"><span>Variante *</span><Select v-model:value="consumo.idVariante" :disabled="!consumo.idProducto || registrandoConsumo" :options="variantesConsumo.map(v => ({ label: v.nombre, value: v.idVarianteProducto }))" placeholder="Elegir variante" /></label>
              <label class="campo-venta"><span>Cantidad *</span><InputNumber v-model:value="consumo.cantidad" :min="0.000001" style="width: 100%" /></label>
              <label v-if="consumo.tipo !== 'INSUMO'" class="campo-venta"><span>Beneficiario</span><Input v-model:value="consumo.beneficiario" :maxlength="120" placeholder="Nombre de quien recibe" /></label>
              <label class="campo-venta"><span>Motivo *</span><Input v-model:value="consumo.motivo" :maxlength="240" placeholder="Explica el consumo" /></label>
            </fieldset>
          </form>
        </div>
      </div>

      <template v-if="panelAbierto === 'consumo'" #footer>
        <div class="flex flex-wrap items-center justify-between gap-3">
          <span class="text-xs text-muted-foreground">Registra únicamente las cantidades reales entregadas.</span>
          <Button v-if="puedeConsumo" type="primary" html-type="submit" form="formulario-consumo-panel" :loading="registrandoConsumo">
            Registrar consumo
          </Button>
          <Tag v-else color="orange">Requiere permiso de cobro</Tag>
        </div>
      </template>
    </Drawer>

    <DialogoVentas :ancho="metodo === 'MIXTO' ? 'min(960px, calc(100vw - 32px))' : 620" :abierto="pestanaActiva && modalCobro" :titulo="correccion ? `Corregir pago · Orden #${correccion.numeroOrden}` : 'Cobrar pedido'" :subtitulo="correccion ? 'Revisa el medio de pago y explica la corrección.' : `Pedido #${pedido?.idPedido ?? ''} · ${nombreReferencia || 'Sin nombre de referencia'}`" :ocupado="cobrando" :con-cambios="estadoCobro !== cobroInicial" :confirmar-deshabilitado="!listo" :confirmar-texto="correccion ? 'Confirmar corrección' : cobroSinConfirmar ? 'Reintentar el mismo cobro' : 'Confirmar cobro'" @cerrar="modalCobro = false" @cerrado="alCerrarDialogo" @confirmar="cobrar">
      <div class="cuerpo-cobro" :class="{ 'cobro-mixto': metodo === 'MIXTO' }">
      <div class="importe-cobro"><span class="text-sm text-muted-foreground">{{ correccion ? 'Total de la venta' : 'Total a cobrar' }}</span><strong>{{ formatearMonto(importe) }}</strong><p v-if="correccion" class="text-xs text-muted-foreground">Pago actual: {{ correccion.pagos.map(p => p.metodo).join(' + ') }}</p></div>
      <Alert v-if="cobroSinConfirmar" type="warning" show-icon message="No se recibió confirmación del servidor." description="Conservamos la misma clave de operación para evitar cobros duplicados. Revisa las ventas del turno antes de cambiar importes o reintenta con los mismos datos."><template #action><Button size="small" @click="revisarCobroPendiente">Ver ventas</Button></template></Alert>
      <div class="metodos-cobro" aria-label="Medio de pago"><button v-for="tipo in metodosDisponibles" :key="tipo" type="button" :aria-pressed="metodo === tipo" :class="{ seleccionado: metodo === tipo }" :disabled="cobrando || mismoMetodo(tipo)" @click="metodo = tipo"><IconifyIcon :icon="tipo === 'EFECTIVO' ? 'lucide:banknote' : tipo === 'QR' ? 'lucide:qr-code' : 'lucide:split'" class="size-6" aria-hidden="true" /><span>{{ tipo === 'EFECTIVO' ? 'Efectivo' : tipo === 'MIXTO' ? 'Mixto' : 'QR' }}</span></button></div>
        <div class="distribucion-cobro">
          <section v-if="metodo !== 'EFECTIVO'" class="seccion-cobro" aria-label="Pago por QR">
            <h3 v-if="metodo === 'MIXTO'" class="encabezado-medio"><IconifyIcon icon="lucide:qr-code" class="size-5" aria-hidden="true" />Pago por QR</h3>
            <label v-if="metodo === 'MIXTO'" class="campo-venta"><span>Importe pagado por QR *</span><InputNumber :value="parteQr ?? undefined" size="large" :precision="2" :min="0.01" :max="importe - 0.01" style="width:100%" placeholder="Indica la parte por QR" @change="v => parteQr = v == null ? null : Number(v)" /></label>
            <div v-if="metodo === 'MIXTO'" class="grid grid-cols-2 gap-3 rounded-lg bg-muted/50 p-3 text-sm"><span>Por QR <strong class="block">{{ formatearMonto(calculo.qr) }}</strong></span><span>En efectivo <strong class="block">{{ formatearMonto(calculo.efectivo) }}</strong></span></div>
            <div class="rounded-lg border border-primary/20 bg-primary/5 p-3"><Checkbox v-model:checked="confirmado">Verifiqué el ingreso de <strong>{{ formatearMonto(calculo.qr) }}</strong> por QR</Checkbox></div>
          </section>
          <section v-if="metodo !== 'QR'" class="seccion-cobro" aria-label="Pago en efectivo">
            <h3 v-if="metodo === 'MIXTO'" class="encabezado-medio"><IconifyIcon icon="lucide:banknote" class="size-5" aria-hidden="true" />Pago en efectivo</h3>
            <label class="campo-venta"><span>Efectivo recibido * <span class="font-normal text-muted-foreground">· debe cubrir {{ formatearMonto(calculo.efectivo) }}</span></span><InputNumber :value="recibido ?? undefined" size="large" :precision="2" :min="0" placeholder="¿Cuánto te entregó el cliente?" style="width:100%" @change="v => recibido = v == null ? null : Number(v)" /></label>
            <div class="flex flex-wrap gap-2"><Button size="large" @click="recibido = calculo.efectivo">Exacto</Button><Button v-for="billete in [20,50,100,200].filter(b => b > calculo.efectivo)" :key="billete" size="large" @click="recibido = billete">Bs {{ billete }}</Button></div>
            <div v-if="recibido != null" class="cambio-cobro" :class="{ insuficiente: calculo.cambio < 0 }"><span>{{ calculo.cambio < 0 ? 'Falta recibir' : 'Cambio a entregar' }}</span><strong>{{ formatearMonto(Math.abs(calculo.cambio)) }}</strong></div>
          </section>
        </div>
      <div v-if="!correccion && necesitaConfirmar" class="rounded-lg border border-warning/30 bg-warning/5 p-3"><Checkbox v-model:checked="tamanoConfirmado">Cocina confirmó los tamaños de las piezas que siguen en preparación</Checkbox></div>
      <label v-if="correccion" class="campo-venta"><span>Motivo de la corrección *</span><Input v-model:value="motivo" :maxlength="240" placeholder="Explica por qué cambia el pago" /></label>
      </div>
      <template #nota><span role="status">{{ ayudaCobro }}</span></template>
    </DialogoVentas>
    <DialogoVentas :abierto="pestanaActiva && modalInterno" titulo="Consumo sin cobro" subtitulo="Registra la salida de los artículos del pedido." :ocupado="registrandoConsumo" :con-cambios="JSON.stringify(interno) !== consumoInicial" confirmar-texto="Registrar consumo" @cerrar="modalInterno = false" @cerrado="alCerrarDialogo" @confirmar="consumirCarrito">
      <div class="rounded-lg bg-muted/50 p-3"><p v-for="i in carrito" :key="i.idVariante" class="py-1 text-sm"><strong>{{ i.cantidad }} ×</strong> {{ i.nombre }}</p></div>
      <label class="campo-venta"><span>Tipo de consumo *</span><Select v-model:value="interno.tipo" :disabled="registrandoConsumo" :options="[{ label: 'Dueño', value: 'DUENO' }, { label: 'Personal', value: 'PERSONAL' }, { label: 'Cortesía', value: 'CORTESIA' }]" @change="valor => interno.beneficiario = valor === 'DUENO' ? 'Dueño' : ''" /></label>
      <label class="campo-venta"><span>Beneficiario *</span><Input v-model:value="interno.beneficiario" :maxlength="120" placeholder="Nombre de quien recibe" /></label><label class="campo-venta"><span>Motivo *</span><Input v-model:value="interno.motivo" :maxlength="240" placeholder="Explica el consumo" /></label><template #nota>Esta operación no registra ingreso de dinero.</template>
    </DialogoVentas>
    <DialogoVentas :abierto="pestanaActiva && !!ficha" :titulo="tipoFicha === 'comprobante' ? 'Comprobante interno de venta' : 'Ficha de reserva (sin pago)'" :subtitulo="tipoFicha === 'comprobante' ? 'Documento interno no fiscal. Cancelar la impresión conserva el cobro.' : 'Reserva pendiente de cobro en caja.'" confirmar-texto="Imprimir" @cerrar="ficha = ''" @confirmar="imprimir"><pre class="whitespace-pre-wrap rounded-lg bg-muted/40 p-4 text-sm">{{ ficha }}</pre></DialogoVentas>
    <DialogoVentas :abierto="pestanaActiva && confirmarNuevaVenta" titulo="Empezar una nueva venta" confirmar-texto="Vaciar pedido y empezar" peligro @cerrar="confirmarNuevaVenta = false" @confirmar="nuevaVenta(); confirmarNuevaVenta = false"><p>El pedido actual tiene {{ cantidadArticulos }} artículos. Se quitarán de esta pantalla para empezar otra venta.</p><p v-if="reserva.length" class="text-sm text-muted-foreground">La reserva seguirá disponible en Pendientes. No se cancelará.</p><p v-if="cobroSinConfirmar" class="text-sm text-destructive">Hay un cobro sin confirmar. Revisa las ventas del turno antes de continuar.</p></DialogoVentas>
    <DialogoVentas :abierto="pestanaActiva && !!reservaEnEspera" titulo="Tienes un pedido en curso" subtitulo="Elige cómo continuar sin mezclar pedidos." confirmar-texto="Descartar pedido actual y abrir reserva" peligro @cerrar="reservaEnEspera = null" @confirmar="confirmarRetomarReserva"><p>El carrito actual tiene {{ cantidadArticulos }} {{ cantidadArticulos === 1 ? 'artículo' : 'artículos' }}. Si abres la reserva #{{ reservaEnEspera?.[0]?.id_despacho }}, el pedido actual se vaciará.</p><div class="flex flex-wrap gap-2"><Button @click="volverAlPedidoActual">Volver al pedido actual</Button></div></DialogoVentas>
    <DialogoAbrirCaja :abierto="pestanaActiva && modalAbrirCaja" :custodia-pendiente="turnoCaja?.custodiaPendiente ?? null" @update:abierto="modalAbrirCaja = $event" @abierta="cargarTurnoCaja" />
    <DialogoRegistrarGasto :abierto="pestanaActiva && modalGastoCaja" :disponible-caja="disponibleCaja" :es-mi-caja="esMiCaja" :sesion-abierta="sesionCajaAbierta" @update:abierto="modalGastoCaja = $event" @registrado="cargarTurnoCaja" />
  </div>
</template>

<style scoped>
.ventas { container-type: inline-size; }
.barra-operacion-ventas { display: flex; flex-wrap: wrap; align-items: center; justify-content: space-between; gap: 8px 12px; padding: 6px 10px; border: 1px solid hsl(var(--border)); border-radius: 12px; background: hsl(var(--card)); }
.accesos-drawer { display: flex; flex-wrap: nowrap; align-items: center; gap: 6px; overflow-x: auto; max-width: 100%; scrollbar-width: thin; }
.chip-panel { display: inline-flex; flex-shrink: 0; height: 36px; align-items: center; gap: 6px; padding: 0 11px; border: 1px solid hsl(var(--border)); border-radius: 9px; background: hsl(var(--background)); color: hsl(var(--foreground)); font-size: 13px; font-weight: 500; white-space: nowrap; transition: border-color .15s, background .15s; }
.chip-panel:not(:disabled):hover, .chip-panel.activo { border-color: hsl(var(--primary)); background: hsl(var(--primary) / 10%); }
.chip-panel:disabled { cursor: not-allowed; opacity: .5; }
.contador-pendientes { display: inline-flex; min-width: 20px; height: 20px; flex-shrink: 0; align-items: center; justify-content: center; padding-inline: 5px; border: 1px solid hsl(var(--primary) / 25%); border-radius: 999px; color: hsl(var(--primary)); background: hsl(var(--primary) / 10%); font-size: 11px; font-weight: 700; }
.estado-operacion { display: flex; flex-wrap: wrap; align-items: center; gap: 8px; }
.estado-caja { display: inline-flex; flex-wrap: wrap; align-items: center; gap: 6px; }
.marcador-cocina { font-size: 12px; }
.marcador-cocina.con-alerta { border-color: hsl(var(--warning)); background: hsl(var(--warning) / 8%); }
.punto-borrador { width: 8px; height: 8px; flex-shrink: 0; border-radius: 999px; background: hsl(var(--primary)); }
:global(.panel-lateral-ventas .ant-drawer-header) { padding: 18px 24px; border-bottom: 1px solid hsl(var(--border)); background: hsl(var(--accent)); }
:global(.panel-lateral-ventas .ant-drawer-header-title) { width: 100%; }
:global(.panel-lateral-ventas .ant-drawer-title) { width: 100%; }
:global(.panel-lateral-ventas .ant-drawer-body) { padding: 20px 24px; }
:global(.panel-lateral-ventas .ant-drawer-footer) { padding: 14px 24px; border-top: 1px solid hsl(var(--border)); }
:global(.panel-lateral-ventas .ant-btn-default:not(:disabled)) { border-color: hsl(var(--primary) / 40%); font-weight: 600; }
:global(.panel-lateral-ventas .ant-btn-default:not(:disabled):hover) { border-color: hsl(var(--primary)); color: hsl(var(--primary)); background: hsl(var(--primary) / 8%); }
.accion-encabezado-panel { display: inline-flex; height: 36px; align-items: center; gap: 6px; padding-inline: 14px; border: 1px solid hsl(var(--primary)); border-radius: 9px; color: hsl(var(--primary)); background: hsl(var(--primary) / 10%); font-weight: 600; }
.accion-encabezado-panel:not(:disabled):hover { border-color: hsl(var(--primary)); color: hsl(var(--primary-foreground)); background: hsl(var(--primary)); }
.cerrar-panel { display: flex; flex-shrink: 0; align-items: center; justify-content: center; width: 36px; height: 36px; border: 1px solid hsl(var(--destructive) / 50%); border-radius: 9px; color: hsl(var(--destructive)); background: hsl(var(--destructive) / 10%); }
.cerrar-panel:hover:not(:disabled) { border-color: hsl(var(--destructive)); color: white; background: hsl(var(--destructive)); }
.cerrar-panel:focus-visible { outline: 2px solid hsl(var(--destructive)); outline-offset: 2px; }
.cerrar-panel:disabled { cursor: not-allowed; opacity: .5; }
@media (max-width: 575px) { :global(.panel-lateral-ventas .ant-drawer-header), :global(.panel-lateral-ventas .ant-drawer-body), :global(.panel-lateral-ventas .ant-drawer-footer) { padding: 14px; } }
.venta-pos { display: grid; grid-template-columns: minmax(0, 1fr); align-items: start; gap: 16px; padding-bottom: calc(84px + env(safe-area-inset-bottom)); }
.panel-pedido { display: flex; min-width: 0; height: min(660px, calc(100dvh - 136px)); flex-direction: column; gap: 12px; scroll-margin-top: 104px; }
.tarjeta-pedido { display: flex; flex: 1; min-height: 0; flex-direction: column; overflow: hidden; }
.tarjeta-pedido :deep(.ant-card-head) { flex-shrink: 0; min-height: 52px; padding: 0 14px; background: var(--sistema-suave); }
.tarjeta-pedido :deep(.ant-card-body) { display: flex; flex: 1; min-height: 0; padding: 0; }
.contenido-pedido { display: grid; flex: 1; min-width: 0; min-height: 0; grid-template-rows: auto minmax(0, 1fr) auto; }
.datos-pedido { padding: 12px 14px; border-bottom: 1px solid hsl(var(--border)); }
.zona-articulos-pedido { min-height: 0; padding: 10px 12px; overflow-y: auto; overscroll-behavior: contain; scrollbar-gutter: stable; }
.zona-articulos-pedido:focus-visible { outline: 2px solid hsl(var(--primary)); outline-offset: -2px; }
.pie-pedido { display: grid; gap: 8px; padding: 12px 14px 8px; border-top: 2px dashed hsl(var(--border)); background: hsl(var(--background)); }
.pedido-vacio { display: flex; min-height: 0; height: 100%; flex-direction: column; align-items: center; justify-content: center; gap: 8px; padding: 12px 0; color: hsl(var(--muted-foreground)); font-size: 13px; text-align: center; }
.estado-vacio { display: flex; min-height: 200px; flex-direction: column; align-items: center; justify-content: center; gap: 12px; color: hsl(var(--muted-foreground)); text-align: center; }
.lineas-pedido { display: grid; gap: 8px; }
.linea-pedido { display: grid; gap: 5px; padding: 8px 10px; border: 1px solid hsl(var(--border)); border-radius: 10px; background: hsl(var(--muted) / 20%); }
.quitar-linea { display: flex; flex-shrink: 0; align-items: center; justify-content: center; width: 44px; height: 44px; border-radius: 8px; color: hsl(var(--destructive)); background: hsl(var(--destructive) / 6%); }
.control-cantidad { display: flex; align-items: center; gap: 4px; }
.control-cantidad > button { display: flex; width: 44px; height: 44px; align-items: center; justify-content: center; border: 1px solid hsl(var(--border)); border-radius: 8px; background: hsl(var(--background)); }
.control-cantidad :deep(input) { padding-inline: 3px; text-align: center; }
.control-cantidad > button:disabled, .quitar-linea:disabled { cursor: not-allowed; opacity: .4; }
.total-pedido { display: flex; flex-wrap: wrap; align-items: center; justify-content: space-between; gap: 12px; }
.total-pedido > strong { color: var(--sistema-acento); letter-spacing: -.03em; font-size: 28px; line-height: 1.2; }
.boton-cobrar { min-height: 48px; border-radius: 14px; font-size: 17px; font-weight: 700; }
.boton-cobrar.ant-btn-primary:enabled {
  background: var(--sistema-color);
  border-color: var(--sistema-color);
  color: var(--sistema-contraste);
}

.boton-cobrar.ant-btn-primary:enabled:hover {
  background: var(--sistema-hover);
  border-color: var(--sistema-hover);
  color: var(--sistema-contraste);
}

.otras-acciones { display: flex; width: 100%; align-items: center; gap: 8px; padding: 4px 0; color: hsl(var(--muted-foreground)); font-size: 12px; text-align: left; }
.acciones-secundarias { display: grid; width: min(280px, calc(100vw - 48px)); gap: 8px; }
.ultima-venta { display: flex; flex-shrink: 0; align-items: center; gap: 12px; padding: 10px 12px; border: 1px solid hsl(var(--success) / 35%); border-radius: 12px; color: hsl(var(--success)); background: hsl(var(--success) / 5%); }
.acceso-pedido { position: fixed; right: 20px; bottom: calc(16px + env(safe-area-inset-bottom)); z-index: 20; display: flex; width: min(390px, calc(100vw - 40px)); align-items: center; justify-content: space-between; gap: 12px; padding: 16px; border-radius: 12px; color: hsl(var(--primary-foreground)); background: hsl(var(--primary)); box-shadow: 0 6px 20px hsl(var(--primary) / 25%); }
.historial-ventas { display: grid; grid-template-columns: minmax(0, 1fr); align-items: start; gap: 16px; }
.lista-ventas { display: grid; max-height: 55dvh; gap: 8px; padding: 2px; overflow-y: auto; }
.venta-turno { display: flex; align-items: center; justify-content: space-between; gap: 10px; padding: 14px 12px; border: 1px solid hsl(var(--border)); border-radius: 10px; text-align: left; }
.venta-turno:hover, .venta-turno.seleccionada { border-color: hsl(var(--primary)); background: hsl(var(--primary) / 5%); }
.ayuda-ventas { padding: 12px; border: 1px solid hsl(var(--border)); border-radius: 10px; background: hsl(var(--muted) / 25%); }
.ayuda-ventas > summary { cursor: pointer; font-size: 13px; font-weight: 500; }
.panel-devolucion { padding: 16px; border: 1px solid hsl(var(--destructive) / 25%); border-radius: 10px; background: hsl(var(--destructive) / 4%); }
.campo-venta { display: grid; min-width: 0; align-content: start; gap: 7px; font-size: 14px; }
.campo-venta > span { font-weight: 500; }
.importe-cobro { display: flex; flex-direction: column; align-items: center; gap: 5px; padding: 18px; border-radius: 12px; background: hsl(var(--primary) / 5%); }
.importe-cobro > strong { font-size: 36px; line-height: 1.2; }
.metodos-cobro { display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); gap: 10px; }
.metodos-cobro > button { display: flex; min-height: 78px; flex-direction: column; align-items: center; justify-content: center; gap: 8px; padding: 10px; border: 1px solid hsl(var(--border)); border-radius: 10px; }
.metodos-cobro > button.seleccionado { border-color: hsl(var(--primary)); color: hsl(var(--primary)); background: hsl(var(--primary) / 7%); }
.metodos-cobro > button:disabled { cursor: not-allowed; opacity: .4; }
.cambio-cobro { display: flex; flex-wrap: wrap; align-items: center; justify-content: space-between; gap: 12px; padding: 16px; border: 1px solid hsl(var(--success) / 25%); border-radius: 10px; color: hsl(var(--success)); background: hsl(var(--success) / 6%); }
.cambio-cobro strong { font-size: 26px; }
.cambio-cobro.insuficiente { border-color: hsl(var(--destructive) / 25%); color: hsl(var(--destructive)); background: hsl(var(--destructive) / 6%); }
.cuerpo-cobro { display: grid; gap: 16px; }
.distribucion-cobro { display: grid; grid-template-columns: minmax(0, 1fr); gap: 16px; }
.seccion-cobro { display: flex; min-width: 0; flex-direction: column; gap: 12px; }
.encabezado-medio { display: flex; align-items: center; gap: 8px; font-size: 14px; font-weight: 600; }
@media (min-width: 768px) {
  .cobro-mixto { gap: 12px; }
  .cobro-mixto .distribucion-cobro { grid-template-columns: repeat(2, minmax(0, 1fr)); align-items: start; gap: 24px; }
  .cobro-mixto .seccion-cobro { padding: 14px; border: 1px solid hsl(var(--border)); border-radius: 12px; }
  .cobro-mixto .importe-cobro { flex-direction: row; justify-content: space-between; padding: 12px 16px; }
  .cobro-mixto .importe-cobro > strong { font-size: 30px; }
  .cobro-mixto .metodos-cobro > button { min-height: 50px; flex-direction: row; }
  .cobro-mixto .cambio-cobro { padding: 12px; }
}
.ventas button:focus-visible { outline: 2px solid hsl(var(--primary)); outline-offset: 2px; }
#ficha-cliente { display: none; }
@container (min-width: 56rem) {
  .venta-pos { grid-template-columns: minmax(0, 1fr) minmax(330px, 390px); padding-bottom: 0; }
  .panel-pedido { position: sticky; top: 104px; height: var(--alto-pedido, calc(100dvh - 188px)); }
  .acceso-pedido { display: none; }
  .historial-ventas { grid-template-columns: minmax(260px, 340px) minmax(0, 1fr); }
}
@media (max-height: 700px) {
  .panel-pedido {
    position: static;
    height: auto;
  }
  .contenido-pedido { grid-template-rows: auto auto auto; }
  .zona-articulos-pedido { max-height: 45dvh; }
  .pedido-vacio { min-height: 112px; }
}
</style>

<style>
@media print {
  body:has(> #ficha-cliente) > :not(#ficha-cliente) { display: none !important; }
  #ficha-cliente { display: block !important; color: black; background: white; white-space: pre-wrap; overflow-wrap: anywhere; font: 12px monospace; max-width: 72mm; }
}
</style>
