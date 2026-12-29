<script lang="ts" setup>
import type { TableColumnsType } from 'ant-design-vue';

import type { EstadoCocina, Pendiente } from '#/api/restaurante/cocina';

import { computed, onActivated, onDeactivated, onMounted, onUnmounted, reactive, ref, watch } from 'vue';

import {
  Alert,
  Button,
  Card,
  Checkbox,
  Col,
  Input,
  InputNumber,
  message,
  Modal,
  Radio,
  RadioGroup,
  Row,
  Segmented,
  Select,
  SelectOption,
  Space,
  Table,
  Tag,
} from 'ant-design-vue';

import * as api from '#/api/restaurante/catalogo';
import { estadoCocina, registrarCocina } from '#/api/restaurante/cocina';
import * as ventas from '#/api/restaurante/ventas';
import { useSesionStore } from '#/store/sesion';
import { disponibilidad } from '#/utils/cocina';
import { nuevaClaveIdempotencia } from '#/utils/idempotencia';
import { paginasSiguientes } from '#/utils/paginacion';
import { usePestanaActiva } from '#/utils/pestana-activa';
import {
  formatearFechaHora,
  formatearMonto,
  intentar,
  requerir,
} from '#/utils/restaurante';
import { agruparVariantes, calcularCobro } from '#/utils/venta';

import CocinaViva from './CocinaViva.vue';

defineOptions({ name: 'Ventas' });

const pestanaActiva = usePestanaActiva();

const sesion = useSesionStore();
const puedeCobrar = computed(() => sesion.tiene('ventas.cobrar'));
const puedeDevolver = computed(() => sesion.tiene('ventas.devolver'));
const puedeConsumo = computed(() => sesion.tiene('ventas.cobrar'));

type Seccion = 'cocina' | 'consulta' | 'consumo' | 'pendientes' | 'pos';
const seccion = ref<Seccion>('pos');
const cocina = ref<EstadoCocina>();
const desactualizada = ref(false);
const insumos = ref<api.Producto[]>([]);
const nombreReferencia = ref('');
const paraLlevar = ref(false);
const tamanoConfirmado = ref(false);
const reserva = ref<Pendiente[]>([]);
const accesoCocina = computed(() => sesion.tiene('cocina.consultar'));
const cuenta = computed(() => new Set(cocina.value?.pendientes.map(p => p.id_despacho)).size);
const SECCIONES = computed(() => [
  { label: 'Nueva venta', value: 'pos' },
  ...(accesoCocina.value ? [
    { label: 'Cocina en vivo', value: 'cocina' },
    { label: `Pendientes (${cuenta.value})`, value: 'pendientes' },
  ] : []),
  { label: 'Historial', value: 'consulta' },
  { label: 'Consumo interno', value: 'consumo' },
]);

let consulta = 0;
let reloj: number | undefined;
async function actualizarCocina() {
  const id = sesion.idSucursal;
  if (!accesoCocina.value || id === null) return;
  const orden = ++consulta;
  const datos = await intentar(() => estadoCocina(id));
  if (orden !== consulta || id !== sesion.idSucursal) return;
  desactualizada.value = !datos;
  if (datos) cocina.value = datos;
}
function iniciarActualizacion() {
  if (reloj !== undefined) return;
  void actualizarCocina();
  reloj = window.setInterval(() => {
    if (!document.hidden) void actualizarCocina();
  }, 15_000);
}
function pausar() {
  window.clearInterval(reloj);
  reloj = undefined;
}
onActivated(iniciarActualizacion);
onDeactivated(pausar);
onUnmounted(pausar);
const saldos = computed(() => {
  const datos = cocina.value;
  const mapa = new Map<number, string>();
  if (datos) {
    for (const id of new Set(datos.composicion.map(c => c.id_variante_producto))) {
      const saldo = disponibilidad(datos.composicion, datos.existencias, id);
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
function retomar(lineas: Pendiente[]) {
  if (carrito.value.length || reserva.value.length) {
    message.warning('Termina el pedido actual o pulsa Nueva venta antes de abrir la reserva.');
    return;
  }
  const datos = lineas[0]!;
  reserva.value = lineas;
  nombreReferencia.value = datos.nombre_referencia;
  canal.value = datos.canal;
  paraLlevar.value = datos.para_llevar;
  seccion.value = 'pos';
}

/* ---------- Carta (productos con variantes) ---------- */

const productos = ref<api.Producto[]>([]);
const cargandoCarta = ref(false);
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
  const sucursal = sesion.idSucursal;
  const todos = await intentar(() => todosLosProductos(sucursal));
  if (sucursal !== sesion.idSucursal) return;
  insumos.value = (todos ?? []).filter(p => p.tipo === 'INSUMO' && p.activo && !p.archivado);
  productos.value = (todos ?? []).filter(
    (p) =>
      p.activo && !p.archivado && !p.agotado && TIPOS_VENDIBLES.has(p.tipo),
  );
  cargandoCarta.value = false;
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

function precioVariante(variante: api.Variante) {
  return canal.value === 'SALON'
    ? variante.precioSalon
    : variante.precioDelivery;
}

function agregar(producto: api.Producto, variante: api.Variante) {
  const precio = precioVariante(variante);
  if (precio === null || precio === undefined) {
    message.warning(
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
  pedido.value = null; // el pedido debe reflejar el carrito antes de cobrar
}

function quitar(item: Item) {
  carrito.value = carrito.value.filter((i) => i !== item);
  pedido.value = null;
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
  seccion.value = 'pendientes';
  message.success(`Reserva #${resultado.idDespacho} sin cobro`);
}
const total = computed(() =>
  carrito.value.reduce((suma, i) => suma + i.cantidad * i.precio, 0),
);

async function guardarPedido() {
  if (carrito.value.length === 0 || sesion.idSucursal === null) return;
  const sucursal = sesion.idSucursal;
  guardandoPedido.value = true;
  const lineas = carrito.value.map((i) => ({
    cantidad: i.cantidad,
    idProducto: i.idProducto,
    idVarianteProducto: i.idVariante,
  }));
  const res = await intentar(() =>
    pedido.value
      ? ventas.editarPedido(
          requerir(sesion.idSucursal),
          pedido.value.idPedido,
          lineas,
        )
      : ventas.crearPedido(requerir(sesion.idSucursal), canal.value, lineas),
  );
  guardandoPedido.value = false;
  if (sucursal !== sesion.idSucursal) return;
  if (res) {
    pedido.value = res;
    message.success(`Pedido #${res.idPedido} guardado`);
  }
}

function nuevaVenta() {
  reserva.value = [];
  nombreReferencia.value = '';
  paraLlevar.value = false;
  tamanoConfirmado.value = false;
  carrito.value = [];
  pedido.value = null;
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
const importe = computed(() => Number(correccion.value?.importeTotal ?? pedido.value?.importeTotal ?? 0));
const calculo = computed(() => calcularCobro(importe.value, metodo.value, parteQr.value, recibido.value));
const listo = computed(() => calculo.value.valido &&
  (metodo.value === 'EFECTIVO' || confirmado.value) &&
  (!correccion.value || (motivo.value.trim() && !mismoMetodo(metodo.value))));
const turno = ref<ventas.VentaTurno[]>([]);
const filtroOrden = ref('');
const ventasVisibles = computed(() => turno.value.filter(
  (venta) => String(venta.numeroOrden).includes(filtroOrden.value.trim()),
));
const ficha = ref('');
let intento = { clave: '', datos: '' };

function mismoMetodo(tipo: string) {
  return correccion.value?.pagos.length === 1 && correccion.value.pagos[0]?.metodo === tipo;
}

function abrirCobro(venta: null | ventas.Venta = null) {
  if (!venta && !pedido.value) return;
  tamanoConfirmado.value = false;
  correccion.value = venta;
  metodo.value = mismoMetodo('EFECTIVO') ? 'QR' : 'EFECTIVO';
  motivo.value = '';
  recibido.value = null;
  parteQr.value = null;
  confirmado.value = false;
  modalCobro.value = true;
}

watch([metodo, parteQr], () => {
  recibido.value = null;
  confirmado.value = false;
});

async function cargarTurno() {
  const sucursal = sesion.idSucursal;
  if (sucursal === null || !sesion.tiene('ventas.consultar')) return;
  const datos = await intentar(() => ventas.ventasTurno(sucursal));
  if (sucursal !== sesion.idSucursal) return;
  turno.value = datos ?? [];
  if (ventaConsultada.value && !modalCobro.value) {
    await buscarVenta(ventaConsultada.value.idVenta);
  }
}

async function verFicha(id: number) {
  const sucursal = requerir(sesion.idSucursal);
  const texto = await intentar(() => ventas.comprobanteVenta(sucursal, id));
  if (sucursal === sesion.idSucursal && texto) ficha.value = texto;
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
      message.info('Sin confirmación. Revisa las ventas del turno antes de cambiar los datos del intento.');
      return;
    }
    modalCobro.value = false;
    if (venta) {
      ventaConsultada.value = res;
      if (ventaCobrada.value?.idVenta === res.idVenta) ventaCobrada.value = res;
      message.success('Pago corregido y caja actualizada');
    } else {
      ventaCobrada.value = res;
      nuevaVenta();
      void actualizarCocina();
      message.success(`Orden #${res.numeroOrden} cobrada`);
    }
  } finally {
    cobrando.value = false;
  }
}

/* ---------- Consulta y devolución ---------- */

const idVentaBuscada = ref<number | undefined>(undefined);
const ventaConsultada = ref<null | ventas.Venta>(null);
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
  const venta = await intentar(() => ventas.obtenerVenta(sucursal, id));
  if (sucursal !== sesion.idSucursal || id !== idVentaBuscada.value) return;
  ventaConsultada.value = venta ?? null;
  devolucion.cantidades = {};
}

watch(seccion, (actual) => {
  void actualizarCocina();
  if (actual === 'consulta') {
    filtroOrden.value = '';
    void cargarTurno();
  }
});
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
  ficha.value = '';
  productos.value = [];
  cocina.value = undefined;
  insumos.value = [];
  void actualizarCocina();
  void cargarCarta();
  if (seccion.value === 'consulta') void cargarTurno();
});

async function devolver() {
  if (!ventaConsultada.value || sesion.idSucursal === null) return;
  const lineas = ventaConsultada.value.lineas
    .map((l) => ({
      cantidad: Number(devolucion.cantidades[l.idVarianteProducto] ?? 0),
      condicion: devolucion.condicion,
      idProducto: l.idProducto,
      idVarianteProducto: l.idVarianteProducto,
    }))
    .filter((l) => l.cantidad > 0);
  if (lineas.length === 0) {
    message.warning('Indique la cantidad a devolver de al menos una línea.');
    return;
  }
  if (!devolucion.motivo.trim()) {
    message.warning('Indique el motivo de la devolución.');
    return;
  }
  devolviendo.value = true;
  const res = await intentar(() =>
    ventas.devolverVenta(
      requerir(sesion.idSucursal),
      requerir(ventaConsultada.value).idVenta,
      {
        lineas,
        motivo: devolucion.motivo.trim(),
      },
    ),
  );
  devolviendo.value = false;
  if (res) {
    message.success(
      `Devolución #${res.idDevolucion} registrada por ${formatearMonto(res.importeTotal)}`,
    );
    devolucion.motivo = '';
    await buscarVenta();
  }
}

const columnasLineas: TableColumnsType<ventas.Linea> = [
  { dataIndex: 'producto', key: 'producto', title: 'Producto' },
  { dataIndex: 'variante', key: 'variante', title: 'Variante' },
  { dataIndex: 'cantidad', key: 'cantidad', title: 'Cantidad', width: 100 },
  { key: 'precio', title: 'Precio', width: 120 },
  { key: 'importe', title: 'Importe', width: 120 },
  { key: 'devolver', title: 'Devolver', width: 140 },
];

/* ---------- Consumo interno ---------- */

const modalInterno = ref(false);
const interno = reactive({beneficiario:'Dueño',motivo:'',tipo:'DUENO' as ventas.TipoConsumo});
let intentoInterno = { clave: '', datos: '' };
async function consumirCarrito() {
  const id = sesion.idSucursal;
  if (!carrito.value.length || registrandoConsumo.value || id === null || reserva.value.length || pedido.value) return;
  if (!interno.beneficiario.trim() || !interno.motivo.trim()) {
    message.warning('Indica el beneficiario y el motivo.');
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
  message.success('Consumo registrado sin ingreso de dinero');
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
    !consumo.idProducto ||
    (consumo.tipo !== 'INSUMO' && !consumo.idVariante) ||
    !consumo.motivo.trim() ||
    sesion.idSucursal === null
  ) {
    message.warning('Complete producto, variante y motivo.');
    return;
  }
  if (registrandoConsumo.value) return;
  const datos = JSON.stringify([sesion.idSucursal, consumo]);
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
  if (res) {
    intentoConsumo.datos = '';
    void actualizarCocina();
    message.success('Consumo interno registrado');
    consumo.motivo = '';
    consumo.beneficiario = consumo.tipo === 'DUENO' ? 'Dueño' : '';
  }
}

onMounted(() => {
  iniciarActualizacion();
  void cargarCarta();
});
</script>

<template>
  <Space class="ventas" direction="vertical" :size="16" style="width: 100%">
    <div class="overflow-x-auto">
      <Segmented v-model:value="seccion" :options="SECCIONES" class="w-max" />
      <Teleport to="body">
        <pre v-if="pestanaActiva && ficha" id="ficha-cliente">{{ ficha }}</pre>
      </Teleport>
    </div>

    <Alert v-if="desactualizada && accesoCocina" type="warning" message="No se pudo actualizar cocina. Verifica la disponibilidad antes de prometer un pedido." />
    <Alert
      v-if="reserva.length && seccion === 'pos'" type="info" show-icon
      :message="`Reserva #${reserva[0]?.id_despacho} · ${nombreReferencia || 'Sin nombre'}`"
      :description="`Elige en la carta las variantes que corresponden a ${ reserva.map(p => `${p.cantidad } × ${ p.nombre } ${ p.tamano}`).join(', ')}`"
/>
    <template v-if="seccion === 'cocina' || seccion === 'pendientes'">
      <CocinaViva
v-if="cocina && accesoCocina" :key="sesion.idSucursal ?? 0" :datos="cocina" :insumos="insumos" :productos="productos"
        :pendientes="seccion === 'pendientes'" @actualizar="actualizarCocina" @cobrar="retomar" @imprimir="texto => ficha = texto"
/>
      <Button v-else @click="actualizarCocina">Actualizar cocina</Button>
    </template>
    <!-- Nueva venta -->
    <div v-else-if="seccion === 'pos'" class="venta-pos">
      <div class="min-w-0">
        <button v-if="carrito.length" type="button" class="acceso-pedido" @click="verPedido">
          Ver pedido · {{ formatearMonto(pedido?.importeTotal ?? total) }}
        </button>
        <Card title="Carta" :loading="cargandoCarta">
          <template #extra><Button @click="cargarCarta">Actualizar carta</Button></template>
          <Space direction="vertical" :size="12" style="width: 100%">
            <RadioGroup v-model:value="canal" :disabled="carrito.length > 0 || !!reserva.length" button-style="solid">
              <Radio value="SALON">Salón</Radio>
              <Radio value="DELIVERY">Delivery</Radio>
            </RadioGroup>
            <div v-for="producto in productos" :key="producto.idProducto">
              <div class="mb-1 font-medium">{{ producto.nombre }}</div>
              <div v-for="grupo in agruparVariantes(producto.variantes)" :key="grupo.tamano" class="mb-3">
                <div v-if="grupo.tamano" class="mb-2 font-semibold">{{ grupo.tamano }}</div>
                <div class="opciones">
                  <Button
                    v-for="{ etiqueta, variante } in grupo.opciones" :key="variante.idVarianteProducto"
                    :disabled="variante.agotado || precioVariante(variante) == null || guardandoPedido || reservando || !puedeCobrar || (!reserva.length && saldos.get(variante.idVarianteProducto) === 'Sin piezas libres')"
                    @click="agregar(producto, variante)"
                  >
                    <strong>{{ etiqueta }}</strong>
                    <span>{{ variante.agotado ? 'Agotada' : precioVariante(variante) == null ? 'Sin precio' : formatearMonto(precioVariante(variante)) }}</span>
                    <small class="block">{{ saldos.get(variante.idVarianteProducto) }}</small>
                  </Button>
                </div>
              </div>
            </div>
            <span
              v-if="!productos.length && !cargandoCarta"
              class="text-gray-400"
            >
              No hay productos vendibles disponibles.
            </span>
          </Space>
        </Card>
      </div>

      <div class="min-w-0">
        <Card id="pedido-actual" title="Pedido">
          <Space direction="vertical" :size="12" style="width: 100%">
            <Input v-model:value="nombreReferencia" :maxlength="60" allow-clear placeholder="Nombre, apellido o mesa (opcional)" />
            <Checkbox v-if="canal === 'SALON'" v-model:checked="paraLlevar" :disabled="!!reserva.length">Para llevar</Checkbox>
            <Alert
              v-if="pedido"
              type="success"
              show-icon
              :message="`Pedido #${pedido.idPedido} · ${pedido.estado}`"
            />
            <span v-if="!carrito.length" class="text-gray-400">Agregue productos desde la carta.</span>
            <div
              v-for="item in carrito"
              :key="item.idVariante"
              class="flex items-center justify-between gap-2"
            >
              <span class="flex-1">{{ item.nombre }}</span>
              <InputNumber
                v-model:value="item.cantidad" :disabled="guardandoPedido || reservando"
                :min="1"
                :precision="0"
                style="width: 80px"
                @change="pedido = null"
              />
              <span class="w-24 text-right">{{
                formatearMonto(item.cantidad * item.precio)
              }}</span>
              <Button size="small" danger :disabled="guardandoPedido || reservando" @click="quitar(item)">✕</Button>
            </div>
            <div
              class="flex justify-between border-t pt-2 text-lg font-semibold"
            >
              <span>Total</span>
              <span>{{
                formatearMonto(pedido ? pedido.importeTotal : total)
              }}</span>
            </div>
            <Space wrap>
              <Button
                v-if="puedeCobrar"
                :disabled="!carrito.length || reservando"
                :loading="guardandoPedido"
                @click="guardarPedido"
              >
                {{ pedido ? 'Actualizar pedido' : 'Guardar pedido' }}
              </Button>
              <Button
                v-if="puedeCobrar"
                type="primary"
                :disabled="!pedido"
                @click="abrirCobro()"
                >
Cobrar
</Button>
              <Button v-if="sesion.tiene('cocina.despachar') && piezasCarrito.length && !pedido && !reserva.length" :disabled="guardandoPedido" :loading="reservando" @click="reservarCarrito">Reservar piezas sin cobrar</Button>
              <Button v-if="puedeConsumo && carrito.length && !reserva.length && !pedido" :disabled="guardandoPedido || reservando" @click="modalInterno = true">Consumo sin cobro</Button>
              <Button :disabled="guardandoPedido || reservando" @click="nuevaVenta">Nueva venta</Button>
            </Space>
            <Alert
              v-if="ventaCobrada"
              type="info"
              show-icon
              :description="ventaCobrada.cambio == null ? 'Pago QR' : `Cambio a entregar · ${ formatearMonto(ventaCobrada.cambio)}`"
              :message="`Última venta: #${ventaCobrada.numeroOrden} · ${formatearMonto(ventaCobrada.importeTotal)}`"
            />
            <Button v-if="ventaCobrada" block size="large" @click="verFicha(ventaCobrada.idVenta)">Ficha del cliente e impresión</Button>
          </Space>
        </Card>
      </div>
    </div>

    <!-- Consulta y devolución -->
    <Card v-else-if="seccion === 'consulta'" title="Ventas del turno">
      <template #extra><Button @click="cargarTurno">Actualizar</Button></template>
      <Input v-model:value="filtroOrden" allow-clear placeholder="Filtrar por número de orden" class="mb-3" />
      <div class="mb-4 flex max-h-56 flex-wrap gap-2 overflow-auto pb-2">
        <Button v-for="v in ventasVisibles" :key="v.idVenta" style="height:auto;padding:12px" :type="ventaConsultada?.idVenta === v.idVenta ? 'primary' : 'default'" @click="buscarVenta(v.idVenta)">
          <strong>Orden #{{ v.numeroOrden }} · {{ formatearMonto(v.importeTotal) }}</strong>
          <div>{{ formatearFechaHora(v.fechaCobro) }}</div>
        </Button>
      </div>
      <Space wrap>
        <InputNumber
          v-model:value="idVentaBuscada"
          :min="1"
          :precision="0"
          placeholder="ID de venta"
          style="width: 200px"
        />
        <Button type="primary" @click="buscarVenta()">Buscar</Button>
      </Space>

      <template v-if="ventaConsultada">
        <div class="mt-4 mb-2">
          {{ ventaConsultada.nombreReferencia || 'Sin nombre' }} · {{ ventaConsultada.paraLlevar ? 'Para llevar' : ventaConsultada.canal }} · Venta <strong>#{{ ventaConsultada.idVenta }}</strong> · Orden
          {{ ventaConsultada.numeroOrden }} ·
          {{ formatearFechaHora(ventaConsultada.fechaCobro) }} · Total
          <strong>{{ formatearMonto(ventaConsultada.importeTotal) }}</strong>
        </div>
        <Space wrap class="mb-4">
          <Tag v-for="p in ventaConsultada.pagos" :key="p.metodo">{{ p.metodo }} · {{ formatearMonto(p.monto) }}</Tag>
          <Button @click="verFicha(ventaConsultada.idVenta)">Ficha del cliente</Button>
          <Button v-if="ventaConsultada.cajaAbierta && sesion.tiene('ventas.corregir_pago')" type="primary" @click="abrirCobro(ventaConsultada)">Corregir pago</Button>
          <Tag v-if="!ventaConsultada.cajaAbierta">Caja cerrada</Tag>
        </Space>
        <Table
          :columns="columnasLineas"
          :data-source="ventaConsultada.lineas"
          :pagination="false"
          row-key="idVarianteProducto"
          size="small"
        >
          <template #bodyCell="{ column, record }">
            <template v-if="column.key === 'precio'">
{{
              formatearMonto(record.precioUnitario)
            }}
</template>
            <template v-else-if="column.key === 'importe'">
{{
              formatearMonto(record.importeTotal)
            }}
</template>
            <template v-else-if="column.key === 'devolver'">
              <InputNumber
                v-if="puedeDevolver"
                v-model:value="
                  devolucion.cantidades[record.idVarianteProducto] as
                    | number
                    | undefined
                "
                :min="0"
                :max="Number(record.cantidad)"
                :precision="3"
                size="small"
                style="width: 110px"
              />
            </template>
          </template>
        </Table>

        <Space
          v-if="puedeDevolver"
          class="mt-4"
          direction="vertical"
          style="width: 100%"
        >
          <Select v-model:value="devolucion.condicion" style="width: 260px">
            <SelectOption value="CERRADO">
Producto cerrado (repone stock)
</SelectOption>
            <SelectOption value="ABIERTO">Producto abierto</SelectOption>
            <SelectOption value="PREPARADO">Producto preparado</SelectOption>
          </Select>
          <Input
            v-model:value="devolucion.motivo"
            placeholder="Motivo de la devolución"
            :maxlength="240"
          />
          <Button danger :loading="devolviendo" @click="devolver">
Registrar devolución
</Button>
        </Space>
      </template>
    </Card>

    <!-- Consumo interno -->
    <Card v-else title="Consumo interno">
      <Alert type="info" class="mb-3" message="Sin ingreso de dinero. Si el dueño o el trabajador paga, usa Nueva venta." />
      <Row :gutter="[12, 12]">
        <Col :xs="24" :md="8">
          <label>
            Tipo *
            <Select v-model:value="consumo.tipo" style="width: 100%">
              <SelectOption value="DUENO">Dueño</SelectOption>
              <SelectOption value="PERSONAL">Personal</SelectOption>
              <SelectOption value="CORTESIA">Cortesía</SelectOption>
              <SelectOption value="INSUMO">Insumo</SelectOption>
            </Select>
          </label>
        </Col>
        <Col :xs="24" :md="8">
          <label>
            Producto *
            <Select
              v-model:value="consumo.idProducto"
              style="width: 100%"
              @change="consumo.idVariante = undefined"
            >
              <SelectOption
                v-for="p in consumo.tipo === 'INSUMO' ? insumos : productos"
                :key="p.idProducto"
                :value="p.idProducto"
                >{{ p.nombre }}</SelectOption>
            </Select>
          </label>
        </Col>
        <Col v-if="consumo.tipo !== 'INSUMO'" :xs="24" :md="8">
          <label>
            Variante *
            <Select
              v-model:value="consumo.idVariante"
              style="width: 100%"
              :disabled="!consumo.idProducto"
            >
              <SelectOption
                v-for="v in variantesConsumo"
                :key="v.idVarianteProducto"
                :value="v.idVarianteProducto"
                >{{ v.nombre }}</SelectOption>
            </Select>
          </label>
        </Col>
        <Col :xs="24" :md="8">
          <label>Cantidad *<InputNumber
              v-model:value="consumo.cantidad"
              :min="0.000001"
              style="width: 100%"
          /></label>
        </Col>
        <Col v-if="consumo.tipo !== 'INSUMO'" :xs="24" :md="8">
          <label>Beneficiario<Input
              v-model:value="consumo.beneficiario"
              :maxlength="120"
          /></label>
        </Col>
        <Col :xs="24" :md="8">
          <label>Motivo *<Input v-model:value="consumo.motivo" :maxlength="240" /></label>
        </Col>
      </Row>
      <Tag v-if="!puedeConsumo" color="orange" class="mt-3">
Requiere permiso «ventas.cobrar»
</Tag>
      <Button
        v-if="puedeConsumo"
        class="mt-4"
        type="primary"
        :loading="registrandoConsumo"
        @click="registrarConsumo"
      >
        Registrar consumo
      </Button>
    </Card>

    <Modal
      :open="pestanaActiva && modalCobro"
      @update:open="modalCobro = $event"
      :title="correccion ? `Corregir pago · Orden #${ correccion.numeroOrden}` : 'Cobrar pedido'"
      :confirm-loading="cobrando" :closable="!cobrando" :mask-closable="false" :keyboard="!cobrando"
      :cancel-button-props="{ disabled: cobrando }" :ok-button-props="{ disabled: !listo }"
      :ok-text="correccion ? 'Confirmar corrección' : 'Confirmar cobro'" cancel-text="Cancelar" @ok="cobrar"
    >
      <fieldset :disabled="cobrando" class="space-y-4 py-3">
        <div class="text-center">
          <div>Total del pedido</div>
          <strong class="text-3xl">{{ formatearMonto(importe) }}</strong>
          <p v-if="correccion">Pago actual · {{ correccion.pagos.map(p => p.metodo).join(' + ') }}</p>
        </div>
        <div class="flex gap-2">
          <Button
            v-for="tipo in metodosDisponibles" :key="tipo"
            class="flex-1" size="large" :type="metodo === tipo ? 'primary' : 'default'"
            :disabled="mismoMetodo(tipo) || cobrando" @click="metodo = tipo"
          >
            {{ tipo === 'EFECTIVO' ? 'Efectivo' : tipo === 'MIXTO' ? 'Mixto' : 'QR' }}
          </Button>
        </div>
        <label v-if="metodo === 'MIXTO'" class="block">Importe por QR
          <InputNumber :value="parteQr ?? undefined" @change="(v) => parteQr = v == null ? null : Number(v)" size="large" :precision="2" :min="0.01" :max="importe - 0.01" style="width:100%" />
        </label>
        <Checkbox v-if="metodo !== 'EFECTIVO'" v-model:checked="confirmado">Verifiqué el ingreso de {{ formatearMonto(calculo.qr) }} por QR</Checkbox>
        <template v-if="metodo !== 'QR'">
          <label class="block">Efectivo recibido · Debe cubrir {{ formatearMonto(calculo.efectivo) }}
            <InputNumber :value="recibido ?? undefined" @change="(v) => recibido = v == null ? null : Number(v)" size="large" :precision="2" :min="0" placeholder="Bs" style="width:100%" />
          </label>
          <Space wrap>
            <Button size="large" @click="recibido = calculo.efectivo">Exacto</Button>
            <Button v-for="billete in [20,50,100,200].filter(b => b > calculo.efectivo)" :key="billete" size="large" @click="recibido = billete">{{ billete }}</Button>
          </Space>
          <div v-if="recibido != null" class="flex items-center justify-between rounded-lg bg-slate-500/10 p-4">
            {{ calculo.cambio < 0 ? 'Falta recibir' : 'Cambio a entregar' }}
            <strong class="text-2xl">{{ formatearMonto(Math.abs(calculo.cambio)) }}</strong>
          </div>
        </template>
        <Checkbox v-if="!correccion && necesitaConfirmar" v-model:checked="tamanoConfirmado">
          Cocina confirmó los tamaños de las piezas que siguen en preparación
        </Checkbox>
        <label v-if="correccion" class="block">Motivo de la corrección
          <Input v-model:value="motivo" :maxlength="240" placeholder="Explica por qué cambias el pago" />
        </label>
      </fieldset>
    </Modal>
    <Modal
      :open="pestanaActiva && modalInterno"
      @update:open="modalInterno = $event"
      title="Consumo sin ingreso de dinero" ok-text="Registrar consumo" cancel-text="Volver"
      :mask-closable="false" :confirm-loading="registrandoConsumo" @ok="consumirCarrito"
>
      <div class="space-y-3">
        <p v-for="i in carrito" :key="i.idVariante">{{ i.cantidad }} × {{ i.nombre }}</p>
        <Select v-model:value="interno.tipo" class="w-full" @change="valor => interno.beneficiario = valor === 'DUENO' ? 'Dueño' : ''">
          <SelectOption value="DUENO">Dueño</SelectOption>
          <SelectOption value="PERSONAL">Personal</SelectOption>
          <SelectOption value="CORTESIA">Cortesía</SelectOption>
        </Select>
        <Input v-model:value="interno.beneficiario" :maxlength="120" placeholder="Beneficiario" />
        <Input v-model:value="interno.motivo" :maxlength="240" placeholder="Motivo del consumo" />
      </div>
    </Modal>
    <Modal :open="pestanaActiva && !!ficha" title="Ficha del cliente" ok-text="Imprimir" cancel-text="Cerrar" @cancel="ficha = ''" @ok="imprimir">
      <pre class="whitespace-pre-wrap">{{ ficha }}</pre>
    </Modal>
  </Space>
</template>

<style scoped>
.ventas {
  container-type: inline-size;
}

.venta-pos {
  display: grid;
  grid-template-columns: minmax(0, 1fr);
  align-items: start;
  gap: 1rem;
}

.acceso-pedido {
  position: sticky;
  top: 72px;
  z-index: 5;
  display: block;
  width: 100%;
  margin-bottom: 0.75rem;
  padding: 12px;
  border-radius: 10px;
  color: white;
  text-align: center;
  background: #11665c;
}

#pedido-actual {
  scroll-margin-top: 85px;
}

@container (min-width: 56rem) {
  .venta-pos {
    grid-template-columns: minmax(0, 5fr) minmax(0, 3fr);
  }

  .acceso-pedido {
    display: none;
  }
}
.opciones { display:grid; grid-template-columns:repeat(auto-fit,minmax(125px,1fr)); gap:10px; }
.opciones button { height:auto; min-height:70px; white-space:normal; padding:10px; }
.opciones strong { display:block; }
#ficha-cliente { display:none; }
</style>

<style>
@media print {
  body:has(> #ficha-cliente) > :not(#ficha-cliente) { display:none !important; }
  #ficha-cliente { display:block !important; color:black; background:white; white-space:pre-wrap; overflow-wrap:anywhere; font:12px monospace; max-width:72mm; }
}
</style>
