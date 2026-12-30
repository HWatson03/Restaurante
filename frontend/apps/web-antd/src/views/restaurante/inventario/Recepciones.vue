<script lang="ts" setup>
import type { TableColumnsType } from 'ant-design-vue';
import type { FilterValue } from 'ant-design-vue/es/table/interface';

import type { Producto, Unidad } from '#/api/restaurante/catalogo';
import type {
  DetalleRecepcion,
  FiltrosRecepciones,
  OpcionesFiltrosRecepciones,
  Recepcion,
  SolicitudRecepcion,
} from '#/api/restaurante/recepciones';

import { computed, nextTick, onBeforeUnmount, onMounted, ref, useId, watch } from 'vue';

import { IconifyIcon } from '@vben/icons';

import {
  Alert,
  Button,
  Card,
  Empty,
  Input,
  InputNumber,
  Modal,
  Select,
  Spin,
  Table,
  Textarea,
  theme,
} from 'ant-design-vue';

import { crearProducto, listarUnidades } from '#/api/restaurante/catalogo';
import {
  listarRecepciones,
  opcionesFiltrosRecepciones,
  registrarRecepcion,
} from '#/api/restaurante/recepciones';
import { useSesionStore } from '#/store/sesion';
import { nuevaClaveIdempotencia } from '#/utils/idempotencia';
import { notificarExito } from '#/utils/notificaciones-api';
import { formatearCantidad, formatearFechaHora, intentar, requerir } from '#/utils/restaurante';

const props = defineProps<{ activa: boolean; articulos: Producto[] }>();
const emit = defineEmits<{ articuloCreado: [producto: Producto]; guardada: [] }>();
const sesion = useSesionStore();
const { token: tokensAntd } = theme.useToken();
const puedeRecibir = computed(() => sesion.tiene('inventario.entradas'));
const puedeDespiezar = computed(() => puedeRecibir.value && sesion.tiene('cocina.preparar'));
const puedeCrearInsumo = computed(() => puedeRecibir.value && sesion.tiene('menu.editar') && sesion.tiene('catalogos.consultar'));

const TAMANO_PAGINA = 20;
const pagina = ref(0);
const registros = ref<Recepcion[]>([]);
const busqueda = ref('');
const busquedaAplicada = ref('');
type CampoFiltro = keyof OpcionesFiltrosRecepciones;
const filtrosColumna = ref<Record<CampoFiltro, string[]>>({ articulos: [], observaciones: [], responsables: [] });
const opcionesHistorial = ref<OpcionesFiltrosRecepciones>();
const errorFiltros = ref(false);
const filasExpandidas = ref<number[]>([]);
let versionCarga = 0;

const filtrosHistorial = computed<FiltrosRecepciones>(() => {
  const { articulos, observaciones, responsables } = filtrosColumna.value;
  return {
    articulos,
    busqueda: busquedaAplicada.value,
    observada: observaciones.length === 1 ? observaciones[0] === 'true' : undefined,
    responsables,
  };
});
const hayFiltros = computed(() => !!busquedaAplicada.value || Object.values(filtrosColumna.value).some((valores) => valores.length));

function filtroDeColumna(campo: CampoFiltro) {
  const seleccion = filtrosColumna.value[campo];
  const valores = [...new Set([...(opcionesHistorial.value?.[campo] ?? []).map(String), ...seleccion])];
  return {
    filterMultiple: true,
    filterSearch: true,
    filteredValue: seleccion,
    filters: valores.sort((a, b) => a.localeCompare(b, 'es')).map((valor) => ({
      text: campo === 'observaciones' ? (valor === 'true' ? 'Con observaciones' : 'Sin observaciones') : valor,
      value: valor,
    })),
  };
}

const columnasRecepciones = computed<TableColumnsType>(() => [
  { key: 'fecha', title: 'Fecha' },
  { key: 'articulos', title: 'Artículos', ...filtroDeColumna('articulos') },
  { align: 'right', key: 'recibidas', responsive: ['lg'], title: 'Recibidas / obtenidas' },
  { align: 'right', key: 'aptas', responsive: ['lg'], title: 'Aptas' },
  { key: 'observaciones', responsive: ['lg'], title: 'Observaciones', ...filtroDeColumna('observaciones') },
  { dataIndex: 'recibidoPor', key: 'responsables', responsive: ['lg'], title: 'Registró', ...filtroDeColumna('responsables') },
  { align: 'right', key: 'detalle', title: 'Detalle' },
]);
const filasHistorial = computed(() =>
  registros.value.map((registro) => ({
    ...registro,
    articuloUnico: registro.detalles.length === 1 ? registro.detalles[0] : undefined,
    articulosObservados: registro.detalles.filter((detalle) => detalle.observada > 0 || detalle.motivo).length,
  })),
);

const unidades = ref<Unidad[]>([]);
const cargandoUnidades = ref(false);
const errorUnidades = ref(false);
const filaNuevoInsumo = ref<number>();
const creandoInsumo = computed(() => filaNuevoInsumo.value !== undefined);
const nombreInsumo = ref('');
const unidadInsumo = ref<number>();
const guardandoInsumo = ref(false);
const erroresInsumo = ref(false);
const confirmarDescarteInsumo = ref(false);
const unidadesActivas = computed(() => unidades.value.filter((unidad) => unidad.activa));
let versionInsumo = 0;
const cargando = ref(false);
const errorCarga = ref(false);
const abierto = ref(false);
const modalVisible = computed(() => props.activa && abierto.value);
const confirmarDescarte = ref(false);
const cuerpoModal = ref<HTMLElement>();
const guardando = ref(false);
const idFormulario = useId();
const mostrarErrores = ref(false);
const origen = ref<DetalleRecepcion>();
const cantidadOrigen = ref<number>();
const errorOrigen = computed(() => !!origen.value && (!cantidadOrigen.value || cantidadOrigen.value < 1));

interface Fila {
  clave: number;
  idProducto?: number;
  mostrarObservacion: boolean;
  motivo: string;
  observada: null | number;
  recibida?: null | number;
  tamano: string;
}

let claveFila = 0;
const filas = ref<Fila[]>([]);
let intento: undefined | { clave: string; cuerpo: string };
let disparador: HTMLElement | undefined;
let focoAntesDeCerrar: HTMLElement | undefined;
let confirmacionPendiente: string | undefined;
const opciones = computed(() =>
  props.articulos
    .filter((a) => a.activo && (!origen.value || (a.tipo === 'INSUMO' && a.idProducto !== origen.value.idProducto)))
    .map((a) => ({ label: a.nombre, value: a.idProducto })),
);

function nombreArticulo(fila: Fila) {
  return opciones.value.find((opcion) => opcion.value === fila.idProducto)?.label;
}

function unidadArticulo(fila: Fila) {
  const idUnidad = props.articulos.find((articulo) => articulo.idProducto === fila.idProducto)?.idUnidadBase;
  return unidades.value.find((unidad) => unidad.idUnidadMedida === idUnidad);
}

function mostrarTamano(fila: Fila) {
  const unidad = unidadArticulo(fila);
  return !!origen.value || !!fila.tamano || (fila.idProducto != null && (!unidad || unidad.tipo === 'UNIDAD'));
}

async function cargarUnidades() {
  const sucursal = sesion.idSucursal;
  const version = versionInsumo;
  if (sucursal === null || !sesion.tiene('catalogos.consultar')) return;
  cargandoUnidades.value = true;
  errorUnidades.value = false;
  const lista = await intentar(() => listarUnidades(sucursal));
  if (version !== versionInsumo || sucursal !== sesion.idSucursal) return;
  cargandoUnidades.value = false;
  errorUnidades.value = !lista;
  if (lista) unidades.value = lista;
}

async function abrirNuevoInsumo(fila: Fila) {
  if (!puedeCrearInsumo.value || guardando.value) return;
  filaNuevoInsumo.value = fila.clave;
  nombreInsumo.value = '';
  unidadInsumo.value = undefined;
  erroresInsumo.value = false;
  confirmarDescarteInsumo.value = false;
  if (!cargandoUnidades.value) void cargarUnidades();
  await nextTick();
  document.getElementById(idCampo('nombre-insumo'))?.focus();
}

async function volverARecepcion() {
  const clave = filaNuevoInsumo.value;
  filaNuevoInsumo.value = undefined;
  confirmarDescarteInsumo.value = false;
  await nextTick();
  if (modalVisible.value) document.getElementById(idCampo('articulo', clave))?.focus();
}

async function seguirConInsumo() {
  confirmarDescarteInsumo.value = false;
  await nextTick();
  document.getElementById(idCampo('nombre-insumo'))?.focus();
}

async function guardarInsumo() {
  const sucursal = sesion.idSucursal;
  if (!puedeCrearInsumo.value || guardandoInsumo.value || confirmarDescarteInsumo.value ||
      !creandoInsumo.value || cargandoUnidades.value || errorUnidades.value || sucursal === null) return;
  erroresInsumo.value = true;
  const unidadValida = unidadesActivas.value.some((unidad) => unidad.idUnidadMedida === unidadInsumo.value);
  if (!nombreInsumo.value.trim() || !unidadValida) {
    await nextTick();
    document.getElementById(idCampo(nombreInsumo.value.trim() ? 'unidad-insumo' : 'nombre-insumo'))?.focus();
    return;
  }
  const version = versionInsumo;
  const clave = filaNuevoInsumo.value;
  guardandoInsumo.value = true;
  const producto = await intentar(() => crearProducto({
    idSucursal: sucursal,
    idUnidadBase: unidadInsumo.value,
    nombre: nombreInsumo.value.trim(),
    permiteDevolucion: false,
    permiteReposicion: false,
    tipo: 'INSUMO',
  }));
  if (version !== versionInsumo || sucursal !== sesion.idSucursal) return;
  guardandoInsumo.value = false;
  if (!producto) return;
  emit('articuloCreado', producto);
  const fila = filas.value.find((actual) => actual.clave === clave);
  if (fila) fila.idProducto = producto.idProducto;
  await volverARecepcion();
  if (modalVisible.value) notificarExito('Insumo creado', idCampo('insumo-creado'));
}

const cantidadDecimal = new Intl.NumberFormat('en-US', {
  maximumFractionDigits: 6,
  minimumFractionDigits: 6,
  useGrouping: false,
});

function cantidadApta(fila: Fila) {
  const { observada, recibida } = fila;
  if (!recibida || !observada || !Number.isFinite(recibida) || !Number.isFinite(observada) ||
      observada < 0 || observada > recibida) return null;

  const total = BigInt(cantidadDecimal.format(recibida).replace('.', ''));
  const noAptas = BigInt(cantidadDecimal.format(observada).replace('.', ''));
  const aptas = (total - noAptas).toString().padStart(7, '0');
  return formatearCantidad(`${aptas.slice(0, -6)}.${aptas.slice(-6)}`);
}

async function cargar(destino = pagina.value, actualizarOpciones = true) {
  const sucursal = sesion.idSucursal;
  const version = ++versionCarga;
  if (sucursal === null) {
    cargando.value = false;
    return;
  }
  pagina.value = destino;
  cargando.value = true;
  errorCarga.value = false;
  const filtros = filtrosHistorial.value;
  const [lista, opciones] = await Promise.all([
    intentar(() => listarRecepciones(sucursal, destino, filtros)),
    actualizarOpciones ? intentar(() => opcionesFiltrosRecepciones(sucursal, filtros)) : undefined,
  ]);
  if (version !== versionCarga || sucursal !== sesion.idSucursal) return;
  cargando.value = false;
  errorCarga.value = !lista;
  registros.value = lista ?? [];
  filasExpandidas.value = filasExpandidas.value.filter((id) => registros.value.some((registro) => registro.idRecepcion === id));
  if (actualizarOpciones) {
    opcionesHistorial.value = opciones;
    errorFiltros.value = !opciones;
  }
}

function aplicarBusqueda(texto: string) {
  busquedaAplicada.value = texto.trim();
  void cargar(0);
}

function cambiarFiltros(_pagina: unknown, filtros: Record<string, FilterValue | null>) {
  for (const campo of ['articulos', 'observaciones', 'responsables'] as const) {
    if (Object.hasOwn(filtros, campo)) filtrosColumna.value[campo] = (filtros[campo] ?? []).map(String);
  }
  void cargar(0);
}

function limpiarFiltros() {
  busqueda.value = '';
  busquedaAplicada.value = '';
  filtrosColumna.value = { articulos: [], observaciones: [], responsables: [] };
  void cargar(0);
}

function alternarDetalle(idRecepcion: number) {
  filasExpandidas.value = filasExpandidas.value.includes(idRecepcion)
    ? filasExpandidas.value.filter((id) => id !== idRecepcion)
    : [...filasExpandidas.value, idRecepcion];
}

function agregarFila() {
  filas.value.push({
    clave: ++claveFila,
    mostrarObservacion: false,
    motivo: '',
    observada: 0,
    tamano: '',
  });
  return claveFila;
}

async function agregarOtraFila() {
  const clave = agregarFila();
  await nextTick();
  document.getElementById(idCampo('articulo', clave))?.focus();
}

function abrir(detalle?: DetalleRecepcion, evento?: MouseEvent) {
  if (guardando.value || guardandoInsumo.value) return;
  filaNuevoInsumo.value = undefined;
  disparador = evento?.currentTarget instanceof HTMLElement ? evento.currentTarget : undefined;
  origen.value = detalle;
  cantidadOrigen.value = undefined;
  confirmarDescarte.value = false;
  mostrarErrores.value = false;
  filas.value = [];
  agregarFila();
  intento = undefined;
  abierto.value = true;
}

defineExpose({ abrir });

function idCampo(campo: string, clave?: number) {
  return clave === undefined ? `${idFormulario}-${campo}` : `${idFormulario}-${clave}-${campo}`;
}

function enfocarPrimerCampo() {
  const id = creandoInsumo.value ? idCampo('nombre-insumo') : origen.value ? idCampo('origen') : idCampo('articulo', filas.value[0]?.clave);
  document.getElementById(id)?.focus();
}

watch([modalVisible, cuerpoModal], ([visible, cuerpo]) => {
  if (visible && cuerpo) enfocarPrimerCampo();
}, { flush: 'post' });

async function solicitarCierre() {
  if (guardandoInsumo.value) return;
  if (creandoInsumo.value) {
    if (confirmarDescarteInsumo.value) return;
    if (!nombreInsumo.value.trim() && unidadInsumo.value === undefined) {
      await volverARecepcion();
    } else {
      confirmarDescarteInsumo.value = true;
      await nextTick();
      document.getElementById(idCampo('seguir-insumo'))?.focus();
    }
    return;
  }
  if (guardando.value || confirmarDescarte.value) return;
  const tieneDatos = cantidadOrigen.value != null || filas.value.some((fila) =>
    fila.idProducto != null || fila.recibida != null || !!fila.observada ||
    !!fila.tamano.trim() || !!fila.motivo.trim(),
  );
  if (!tieneDatos) {
    abierto.value = false;
    return;
  }
  focoAntesDeCerrar = document.activeElement instanceof HTMLElement ? document.activeElement : undefined;
  confirmarDescarte.value = true;
  await nextTick();
  document.getElementById(idCampo('seguir-editando'))?.focus();
}

async function seguirEditando() {
  confirmarDescarte.value = false;
  await nextTick();
  if (focoAntesDeCerrar && cuerpoModal.value?.contains(focoAntesDeCerrar)) {
    focoAntesDeCerrar.focus();
  } else {
    enfocarPrimerCampo();
  }
}

function restaurarFoco() {
  if (abierto.value) return;
  const titulo = confirmacionPendiente;
  confirmacionPendiente = undefined;
  if (!props.activa) return;

  const destino = disparador?.isConnected ? disparador : document.getElementById(idCampo('recibir'));
  destino?.focus({ preventScroll: true });
  if (titulo) mostrarConfirmacion(titulo);
}

function mostrarConfirmacion(titulo: string) {
  notificarExito(titulo, idCampo('confirmacion'));
}

function puedeUsarComoOrigen(detalle: DetalleRecepcion) {
  return puedeDespiezar.value && detalle.despiezable && detalle.apta > 0 &&
    props.articulos.some((a) => a.idProducto === detalle.idProducto && a.activo && a.tipo === 'INSUMO');
}

function erroresDeFila(fila: Fila) {
  const noAptas = fila.observada ?? 0;
  return {
    articulo: !fila.idProducto,
    motivo: noAptas > 0 && !fila.motivo.trim(),
    noAptas: noAptas < 0 || (fila.recibida != null && noAptas > fila.recibida),
    total: !fila.recibida || fila.recibida <= 0,
  };
}

const erroresPorFila = computed(() =>
  Object.fromEntries(filas.value.map((fila) => [fila.clave, erroresDeFila(fila)])),
);

const ordenCampos = ['articulo', 'total', 'noAptas', 'motivo'] as const;

function errorVisible(clave: number, campo: keyof ReturnType<typeof erroresDeFila>) {
  return mostrarErrores.value && !!erroresPorFila.value[clave]?.[campo];
}

async function guardar() {
  const sucursal = sesion.idSucursal;
  if (guardando.value || creandoInsumo.value || confirmarDescarte.value || !puedeRecibir.value || sucursal === null) return;
  if (origen.value && !puedeDespiezar.value) return;
  mostrarErrores.value = true;
  let primerError = errorOrigen.value ? idCampo('origen') : undefined;
  for (const fila of filas.value) {
    const errores = erroresDeFila(fila);
    if (errores.motivo || errores.noAptas) fila.mostrarObservacion = true;
    const campo = ordenCampos.find((nombre) => errores[nombre]);
    if (!primerError && campo) primerError = idCampo(campo, fila.clave);
  }
  if (primerError) {
    await nextTick();
    document.getElementById(primerError)?.focus();
    return;
  }

  const body: SolicitudRecepcion = {
    cantidadOrigen: cantidadOrigen.value,
    idDetalleOrigen: origen.value?.idDetalle,
    lineas: filas.value.map((f) => ({
      idProducto: requerir(f.idProducto),
      motivo: f.motivo.trim() || undefined,
      observada: f.observada ?? 0,
      recibida: requerir(f.recibida),
      tamano: f.tamano.trim() || undefined,
    })),
  };
  const cuerpo = JSON.stringify([sucursal, body]);
  if (intento?.cuerpo !== cuerpo) intento = { clave: nuevaClaveIdempotencia(), cuerpo };
  const clave = intento.clave;
  guardando.value = true;
  const registro = await intentar(() => registrarRecepcion(sucursal, body, clave));
  guardando.value = false;
  if (!registro || sesion.idSucursal !== sucursal) return;
  if (modalVisible.value) {
    confirmacionPendiente = origen.value ? 'Despiece registrado' : 'Recepción registrada';
  }
  abierto.value = false;
  emit('guardada');
  await cargar(0);
}

onMounted(() => {
  void cargar();
  void cargarUnidades();
});

onBeforeUnmount(() => {
  versionInsumo++;
});

watch(() => sesion.idSucursal, () => {
  versionInsumo++;
  abierto.value = false;
  filaNuevoInsumo.value = undefined;
  guardandoInsumo.value = false;
  confirmarDescarteInsumo.value = false;
  cargandoUnidades.value = false;
  registros.value = [];
  opcionesHistorial.value = undefined;
  errorFiltros.value = false;
  filasExpandidas.value = [];
  unidades.value = [];
  limpiarFiltros();
  void cargarUnidades();
});
</script>

<template>
  <Card title="Recepciones">
    <template #extra>
      <Button v-if="puedeRecibir" :id="idCampo('recibir')" type="primary" @click="abrir(undefined, $event)">
        Recibir insumos
      </Button>
    </template>


    <div class="mb-4 flex flex-wrap items-center gap-2">
      <Input.Search
        v-model:value="busqueda"
        aria-label="Buscar recepciones"
        placeholder="Artículo, responsable o motivo"
        class="w-full sm:max-w-sm"
        :maxlength="160"
        allow-clear
        @search="aplicarBusqueda"
      />
      <Button v-if="hayFiltros || busqueda" @click="limpiarFiltros">Limpiar filtros</Button>
    </div>

    <Alert v-if="errorCarga" type="error" show-icon message="No se pudieron cargar las recepciones.">
      <template #action><Button size="small" @click="cargar()">Reintentar</Button></template>
    </Alert>
    <Alert v-else-if="errorFiltros" class="mb-3" type="warning" show-icon message="No se pudieron cargar las opciones de filtro.">
      <template #action><Button size="small" @click="cargar()">Reintentar</Button></template>
    </Alert>
    <Spin :spinning="cargando">
      <Table
        :columns="columnasRecepciones"
        :data-source="filasHistorial"
        :expanded-row-keys="filasExpandidas"
        :pagination="false"
        :show-expand-column="false"
        :style="{ '--recepcion-aviso-fondo': tokensAntd.colorWarningBg }"
        row-key="idRecepcion"
        size="small"
        @change="cambiarFiltros"
      >
        <template #emptyText>
          <Empty v-if="!cargando && !errorCarga" :description="pagina > 0 ? 'No hay más recepciones.' : hayFiltros ? 'No hay recepciones que coincidan.' : 'Aún no hay recepciones registradas.'" />
        </template>
        <template #bodyCell="{ column, record }">
          <template v-if="column.key === 'fecha'">
            <span>{{ formatearFechaHora(record.fecha) }}</span>
            <span v-if="record.idDetalleOrigen" class="block text-xs font-medium text-muted-foreground">
              Despiece
            </span>
          </template>
          <template v-else-if="column.key === 'articulos'">
            <strong v-if="record.articuloUnico" class="break-words">
              {{ record.articuloUnico.nombreProducto }}{{ record.articuloUnico.tamano ? ` · ${record.articuloUnico.tamano}` : '' }}
            </strong>
            <strong v-else>{{ record.detalles.length }} artículos</strong>
            <span v-if="record.articulosObservados" class="recepciones-detalle-observacion mt-1 block w-fit rounded-md border px-2 py-0.5 text-xs text-foreground min-[992px]:hidden">
              Con observaciones
            </span>
          </template>
          <template v-else-if="column.key === 'recibidas' || column.key === 'aptas'">
            <span class="tabular-nums">
              {{ formatearCantidad(column.key === 'recibidas' ? record.articuloUnico?.recibida : record.articuloUnico?.apta) }}
            </span>
          </template>
          <template v-else-if="column.key === 'observaciones'">
            <span v-if="record.articulosObservados" class="recepciones-detalle-observacion inline-block rounded-md border px-2 py-1 text-xs font-medium text-foreground">
              <template v-if="record.articuloUnico">
                {{ record.articuloUnico.observada > 0 ? `${formatearCantidad(record.articuloUnico.observada)} observadas` : 'Con observación' }}
              </template>
              <template v-else>
                {{ record.articulosObservados }} {{ record.articulosObservados === 1 ? 'artículo observado' : 'artículos observados' }}
              </template>
            </span>
            <span v-else class="text-muted-foreground">—</span>
          </template>
          <template v-else-if="column.key === 'detalle'">
            <Button
              size="small"
              :aria-expanded="filasExpandidas.includes(record.idRecepcion)"
              :aria-controls="filasExpandidas.includes(record.idRecepcion) ? idCampo('detalle-recepcion', record.idRecepcion) : undefined"
              @click="alternarDetalle(record.idRecepcion)"
            >
              <template #icon>
                <IconifyIcon
                  aria-hidden="true"
                  class="mr-1 inline-block size-3.5 align-text-bottom"
                  :icon="filasExpandidas.includes(record.idRecepcion) ? 'lucide:chevron-up' : 'lucide:chevron-down'"
                />
              </template>
              {{ filasExpandidas.includes(record.idRecepcion) ? 'Ocultar detalle' : 'Ver detalle' }}
            </Button>
          </template>
        </template>
        <template #expandedRowRender="{ record: registro }">
          <div :id="idCampo('detalle-recepcion', registro.idRecepcion)" class="rounded-md border border-border bg-card px-4">
            <p v-if="registro.idDetalleOrigen && registro.cantidadOrigen" class="pt-3 text-sm text-muted-foreground">
              {{ formatearCantidad(registro.cantidadOrigen) }} unidades de origen
            </p>
            <p class="pt-3 text-xs text-muted-foreground min-[992px]:hidden">
              Registró {{ registro.recibidoPor }}
            </p>
            <div class="divide-y divide-border">
              <div
                v-for="detalle in registro.detalles"
                :key="detalle.idDetalle"
                class="grid items-start gap-3 py-3 md:grid-cols-[minmax(0,1fr)_minmax(0,1fr)_minmax(0,1.6fr)_auto]"
              >
                <h4 class="min-w-0 break-words text-sm font-semibold text-foreground">
                  {{ detalle.nombreProducto }}{{ detalle.tamano ? ` · ${detalle.tamano}` : '' }}
                </h4>
                <p class="text-sm text-foreground">
                  <strong class="tabular-nums">{{ formatearCantidad(detalle.recibida) }}</strong>
                  {{ registro.idDetalleOrigen ? 'obtenidas' : 'recibidas' }}
                  · <strong class="tabular-nums">{{ formatearCantidad(detalle.apta) }}</strong> aptas
                </p>
                <div
                  v-if="detalle.observada > 0 || detalle.motivo"
                  class="recepciones-detalle-observacion flex w-full min-w-0 items-start gap-2 rounded-md border px-3 py-2 text-sm text-foreground md:col-start-3"
                >
                  <IconifyIcon aria-hidden="true" class="mt-0.5 size-4 shrink-0" icon="lucide:triangle-alert" />
                  <div class="min-w-0 break-words">
                    <strong v-if="detalle.observada > 0">
                      {{ formatearCantidad(detalle.observada) }} observadas
                    </strong>
                    <p v-if="detalle.motivo">Motivo: {{ detalle.motivo }}</p>
                  </div>
                </div>
                <Button v-if="puedeUsarComoOrigen(detalle)" class="justify-self-start md:col-start-4 md:justify-self-end" size="small" :disabled="cargando" @click="abrir(detalle, $event)">
                  Despiezar
                </Button>
              </div>
            </div>
          </div>
        </template>
      </Table>
    </Spin>
    <div v-if="pagina > 0 || registros.length === TAMANO_PAGINA" class="mt-4 flex justify-end gap-2">
      <Button :disabled="cargando || pagina === 0" @click="cargar(pagina - 1, false)">Anterior</Button>
      <Button :disabled="cargando || registros.length < TAMANO_PAGINA" @click="cargar(pagina + 1, false)">Siguiente</Button>
    </div>

    <Modal
      :open="modalVisible"
      :after-close="restaurarFoco"
      :closable="false"
      :keyboard="!guardando && !guardandoInsumo"
      :mask-closable="false"
      wrap-class-name="modal-recepcion-insumos"
      :width="creandoInsumo ? '520px' : '800px'"
      centered
      @cancel="solicitarCierre"
    >
      <template #title>
        <div class="flex min-h-8 items-center justify-between gap-4">
          <span class="text-base font-semibold">{{ creandoInsumo ? 'Nuevo insumo' : origen ? 'Registrar despiece' : 'Recibir insumos' }}</span>
          <button
            type="button"
            class="cerrar-modal-recepcion"
            aria-label="Cerrar"
            title="Cerrar"
            :disabled="guardando || guardandoInsumo"
            @click="solicitarCierre"
          >
            <IconifyIcon aria-hidden="true" class="size-5" icon="lucide:x" />
          </button>
        </div>
      </template>
      <form
        v-if="creandoInsumo"
        :id="idCampo('formulario-insumo')"
        class="grid gap-4"
        @submit.prevent="guardarInsumo"
      >
        <label class="grid gap-1.5">
          <span>Nombre del insumo *</span>
          <Input
            :id="idCampo('nombre-insumo')"
            v-model:value="nombreInsumo"
            :disabled="guardandoInsumo"
            :maxlength="160"
            :aria-invalid="erroresInsumo && !nombreInsumo.trim()"
            :aria-describedby="erroresInsumo && !nombreInsumo.trim() ? idCampo('nombre-insumo-error') : undefined"
            :status="erroresInsumo && !nombreInsumo.trim() ? 'error' : undefined"
            placeholder="Ej. Harina de trigo"
          />
          <span v-if="erroresInsumo && !nombreInsumo.trim()" :id="idCampo('nombre-insumo-error')" class="text-xs text-destructive">
            Escribe el nombre del insumo.
          </span>
        </label>
        <label class="grid gap-1.5">
          <span>Cómo se cuenta el stock *</span>
          <Select
            :id="idCampo('unidad-insumo')"
            v-model:value="unidadInsumo"
            :disabled="guardandoInsumo || cargandoUnidades || errorUnidades"
            :loading="cargandoUnidades"
            :options="unidadesActivas.map((unidad) => ({ label: `${unidad.nombre} (${unidad.simbolo})`, value: unidad.idUnidadMedida }))"
            :aria-invalid="erroresInsumo && !unidadInsumo"
            :aria-describedby="idCampo('unidad-insumo-ayuda')"
            :status="erroresInsumo && !unidadInsumo ? 'error' : undefined"
            show-search
            option-filter-prop="label"
            placeholder="Elegir cómo se cuenta"
          />
          <span :id="idCampo('unidad-insumo-ayuda')" class="text-xs" :class="erroresInsumo && !unidadInsumo ? 'text-destructive' : 'text-muted-foreground'">
            {{ erroresInsumo && !unidadInsumo ? 'Selecciona una unidad de medida.' : 'Ejemplos: harina por kilo, aceite por litro o huevos por unidad.' }}
          </span>
        </label>
        <Alert v-if="errorUnidades" type="error" show-icon message="No se pudieron cargar las unidades de medida.">
          <template #action><Button size="small" :disabled="guardandoInsumo" @click="cargarUnidades">Reintentar</Button></template>
        </Alert>
        <Alert v-else-if="!cargandoUnidades && !unidadesActivas.length" type="warning" show-icon message="No hay unidades de medida activas. Debes configurar una en Catálogo → Unidades de medida para crear el insumo." />
        <p class="text-sm text-muted-foreground">Al guardar, el insumo quedará seleccionado en esta recepción. Luego podrás registrar la cantidad recibida.</p>
      </form>
      <div v-show="!creandoInsumo" ref="cuerpoModal" class="space-y-4">
        <label v-if="origen" class="grid max-w-xs gap-1.5">
          <span>Cuántas unidades de {{ origen.nombreProducto }} vas a despiezar</span>
          <InputNumber
            :id="idCampo('origen')"
            v-model:value="cantidadOrigen"
            :aria-invalid="mostrarErrores && errorOrigen"
            :aria-describedby="mostrarErrores && errorOrigen ? idCampo('origen-error') : undefined"
            :disabled="guardando"
            :min="1"
            :max="origen.apta"
            :precision="0"
            :status="mostrarErrores && errorOrigen ? 'error' : undefined"
            style="width: 100%"
          />
          <span v-if="mostrarErrores && errorOrigen" :id="idCampo('origen-error')" class="text-xs text-destructive">
            Indica cuántas unidades vas a despiezar.
          </span>
        </label>
        <section
          v-for="(fila, indice) in filas"
          :key="fila.clave"
          :aria-labelledby="`${idFormulario}-articulo-${fila.clave}`"
          class="overflow-hidden rounded-lg border border-border bg-card"
        >
          <header class="flex flex-wrap items-center justify-between gap-2 border-b border-border bg-muted px-3 py-2 sm:px-4">
            <h3 :id="`${idFormulario}-articulo-${fila.clave}`" class="min-w-0 break-words font-semibold text-foreground">
              {{ nombreArticulo(fila) ?? `Artículo ${indice + 1}` }}
            </h3>
            <Button
              v-if="filas.length > 1"
              size="small"
              danger
              :aria-label="nombreArticulo(fila) ? `Quitar ${nombreArticulo(fila)}, artículo ${indice + 1}` : `Quitar artículo ${indice + 1}`"
              :disabled="guardando"
              @click="filas.splice(indice, 1)"
            >
              <template #icon>
                <IconifyIcon aria-hidden="true" class="mr-1 inline-block size-3.5 align-text-bottom" icon="lucide:trash-2" />
              </template>
              Quitar artículo
            </Button>
          </header>
          <div
            class="grid gap-3 p-3 sm:grid-cols-2 sm:p-4"
            :class="mostrarTamano(fila)
              ? 'lg:grid-cols-[minmax(0,2fr)_minmax(0,1fr)_minmax(0,1fr)]'
              : 'lg:grid-cols-[minmax(0,2fr)_minmax(0,1fr)]'"
          >
            <div class="grid min-w-0 content-start gap-1">
              <div class="flex flex-wrap items-center justify-between gap-2">
                <label :for="idCampo('articulo', fila.clave)">{{ origen ? 'Pieza obtenida' : 'Artículo recibido' }}</label>
                <Button
                  v-if="puedeCrearInsumo"
                  size="small"
                  class="recepciones-agregar"
                  :disabled="guardando || confirmarDescarte"
                  @click="abrirNuevoInsumo(fila)"
                >
                  <template #icon><IconifyIcon aria-hidden="true" class="mr-1 inline-block size-3.5 align-text-bottom" icon="lucide:plus" /></template>
                  Nuevo insumo
                </Button>
              </div>
              <Select
                :id="idCampo('articulo', fila.clave)"
                v-model:value="fila.idProducto"
                :aria-invalid="errorVisible(fila.clave, 'articulo')"
                :aria-describedby="errorVisible(fila.clave, 'articulo') ? idCampo('articulo-error', fila.clave) : undefined"
                :options="opciones"
                :disabled="guardando"
                :status="errorVisible(fila.clave, 'articulo') ? 'error' : undefined"
                show-search
                option-filter-prop="label"
                placeholder="Seleccionar artículo"
              />
              <span v-if="errorVisible(fila.clave, 'articulo')" :id="idCampo('articulo-error', fila.clave)" class="text-xs text-destructive">
                Selecciona un artículo.
              </span>
            </div>
            <label class="grid gap-1">
              <span>
                {{ origen ? 'Total obtenido' : 'Total recibido' }}<template v-if="unidadArticulo(fila)"> ({{ unidadArticulo(fila)?.simbolo }})</template>
              </span>
              <InputNumber
                :id="idCampo('total', fila.clave)"
                v-model:value="fila.recibida"
                :aria-invalid="errorVisible(fila.clave, 'total')"
                :aria-describedby="errorVisible(fila.clave, 'total') ? idCampo('total-error', fila.clave) : undefined"
                :disabled="guardando"
                :min="origen ? 1 : 0.000001"
                :precision="origen ? 0 : undefined"
                :status="errorVisible(fila.clave, 'total') ? 'error' : undefined"
                style="width: 100%"
              />
              <span v-if="errorVisible(fila.clave, 'total')" :id="idCampo('total-error', fila.clave)" class="text-xs text-destructive">
                Ingresa una cantidad mayor que cero.
              </span>
            </label>
            <label v-if="mostrarTamano(fila)" class="grid gap-1">
              <span>Tamaño (opcional)</span>
              <Input v-model:value="fila.tamano" :disabled="guardando" :maxlength="60" />
            </label>
            <div
              class="recepciones-reporte col-span-full min-w-0"
              :style="{
                '--recepcion-aviso-fondo': tokensAntd.colorWarningBg,
                '--recepcion-aviso-fondo-activo': tokensAntd.colorWarningBgHover,
              }"
            >
              <Button
                :id="idCampo('reportar', fila.clave)"
                class="recepciones-observacion"
                :aria-controls="fila.mostrarObservacion ? idCampo('observacion', fila.clave) : undefined"
                :aria-expanded="fila.mostrarObservacion"
                :disabled="guardando"
                @click="fila.mostrarObservacion = !fila.mostrarObservacion"
              >
                <template #icon>
                  <IconifyIcon aria-hidden="true" class="size-4 shrink-0" icon="lucide:triangle-alert" />
                </template>
                {{
                  fila.observada
                    ? `Piezas no aptas: ${formatearCantidad(fila.observada)}`
                    : 'Reportar piezas no aptas'
                }}
              </Button>
              <div
                v-if="fila.mostrarObservacion"
                :id="idCampo('observacion', fila.clave)"
                :aria-labelledby="idCampo('reportar', fila.clave)"
                class="recepciones-detalle-observacion mt-2 grid gap-3 rounded-md border p-3 sm:grid-cols-2"
                role="group"
              >
                <label class="grid content-start gap-1">
                  <span>Cantidad no apta</span>
                  <InputNumber
                    :id="idCampo('noAptas', fila.clave)"
                    v-model:value="fila.observada"
                    :aria-invalid="errorVisible(fila.clave, 'noAptas')"
                    :aria-describedby="errorVisible(fila.clave, 'noAptas') ? idCampo('noAptas-error', fila.clave) : undefined"
                    :disabled="guardando"
                    :min="0"
                    :max="fila.recibida ?? undefined"
                    :precision="origen ? 0 : undefined"
                    :status="errorVisible(fila.clave, 'noAptas') ? 'error' : undefined"
                    style="width: 100%"
                  />
                  <span v-if="errorVisible(fila.clave, 'noAptas')" :id="idCampo('noAptas-error', fila.clave)" class="text-xs text-destructive">
                    Ingresa una cantidad entre cero y el total.
                  </span>
                </label>
                <label class="grid gap-1">
                  <span>Motivo</span>
                  <Textarea
                    :id="idCampo('motivo', fila.clave)"
                    v-model:value="fila.motivo"
                    :aria-invalid="errorVisible(fila.clave, 'motivo')"
                    :aria-describedby="errorVisible(fila.clave, 'motivo') ? idCampo('motivo-error', fila.clave) : undefined"
                    :disabled="guardando"
                    :maxlength="240"
                    :rows="2"
                    :status="errorVisible(fila.clave, 'motivo') ? 'error' : undefined"
                    placeholder="Ej. Llegaron con puro hueso"
                  />
                  <span v-if="errorVisible(fila.clave, 'motivo')" :id="idCampo('motivo-error', fila.clave)" class="text-xs text-destructive">
                    Indica por qué las piezas quedaron fuera del stock.
                  </span>
                </label>
                <p class="text-sm sm:col-span-2" aria-live="polite">
                  <template v-if="cantidadApta(fila) !== null">
                    <strong>{{ cantidadApta(fila) }} al stock</strong> · {{ formatearCantidad(fila.observada) }} observadas
                  </template>
                  <span v-else class="text-xs text-muted-foreground">Incluye las no aptas en el total.</span>
                </p>
              </div>
            </div>
          </div>
        </section>
        <Button
          block
          class="recepciones-agregar"
          :disabled="guardando || filas.length >= 100"
          @click="agregarOtraFila"
        >
          <template #icon>
            <IconifyIcon aria-hidden="true" class="mr-1 inline-block size-4 align-text-bottom" icon="lucide:plus" />
          </template>
          Agregar otro artículo
        </Button>
      </div>
      <template #footer>
        <template v-if="creandoInsumo">
          <div v-if="confirmarDescarteInsumo" class="space-y-3">
            <Alert type="warning" show-icon message="¿Descartar el nuevo insumo sin guardar?" />
            <div class="flex flex-wrap justify-end gap-2">
              <Button :id="idCampo('seguir-insumo')" @click="seguirConInsumo">Seguir editando</Button>
              <Button danger @click="volverARecepcion">Descartar cambios</Button>
            </div>
          </div>
          <Button
            v-else
            type="primary"
            html-type="submit"
            :form="idCampo('formulario-insumo')"
            :loading="guardandoInsumo"
            :disabled="cargandoUnidades || errorUnidades || !unidadesActivas.length || !puedeCrearInsumo"
          >Guardar insumo</Button>
        </template>
        <div v-else-if="confirmarDescarte" class="space-y-3">
          <Alert type="warning" show-icon message="¿Descartar los datos sin registrar?" />
          <div class="flex flex-wrap justify-end gap-2">
            <Button :id="idCampo('seguir-editando')" @click="seguirEditando">Seguir editando</Button>
            <Button danger @click="abierto = false">Descartar cambios</Button>
          </div>
        </div>
        <Button v-else type="primary" :loading="guardando" :disabled="!opciones.length" @click="guardar">
          {{ origen ? 'Registrar despiece' : 'Registrar recepción' }}
        </Button>
      </template>
    </Modal>
  </Card>
</template>

<style scoped>
:global(.modal-recepcion-insumos .ant-modal-content) {
  display: flex;
  flex-direction: column;
  max-height: calc(100dvh - 2rem);
  padding: 0;
}

:global(.modal-recepcion-insumos .ant-modal-header) {
  flex-shrink: 0;
  margin: 0;
  padding: 0.75rem 1.5rem;
  border-block-end: 1px solid hsl(var(--border));
  background: hsl(var(--accent));
}

:global(.modal-recepcion-insumos .ant-modal-body) {
  overflow-y: auto;
  padding: 1.25rem 1.5rem;
}

:global(.modal-recepcion-insumos .ant-modal-footer) {
  flex-shrink: 0;
  margin: 0;
  padding: 0.75rem 1.5rem;
  border-block-start: 1px solid hsl(var(--border));
}

.cerrar-modal-recepcion {
  display: grid;
  width: 2rem;
  height: 2rem;
  flex-shrink: 0;
  place-items: center;
  border: 1px solid hsl(var(--destructive));
  border-radius: 50%;
  background: hsl(var(--destructive) / 0.1);
  color: hsl(var(--destructive));
}

.cerrar-modal-recepcion:hover:not(:disabled) {
  background: hsl(var(--destructive) / 0.2);
}

.cerrar-modal-recepcion:focus-visible {
  outline: 2px solid hsl(var(--destructive));
  outline-offset: 2px;
}

.cerrar-modal-recepcion:disabled {
  cursor: not-allowed;
  opacity: 0.5;
}

.recepciones-reporte,
.recepciones-detalle-observacion {
  --recepcion-aviso-contorno: color-mix(in srgb, hsl(var(--warning)) 48%, hsl(var(--foreground)));
}

.recepciones-observacion {
  display: inline-flex;
  align-items: center;
  gap: 0.5rem;
}

.recepciones-observacion:not(:disabled) {
  border-color: var(--recepcion-aviso-contorno);
  background-color: color-mix(in srgb, hsl(var(--warning)) 16%, var(--recepcion-aviso-fondo));
  color: color-mix(in srgb, hsl(var(--warning)) 34%, hsl(var(--foreground)));
}

.recepciones-observacion:not(:disabled):hover,
.recepciones-observacion[aria-expanded='true']:not(:disabled) {
  background-color: color-mix(in srgb, hsl(var(--warning)) 23%, var(--recepcion-aviso-fondo-activo));
}

.recepciones-detalle-observacion {
  border-color: color-mix(in srgb, var(--recepcion-aviso-contorno) 40%, hsl(var(--border)));
  border-inline-start: 3px solid var(--recepcion-aviso-contorno);
  background-color: var(--recepcion-aviso-fondo);
}

.recepciones-agregar:not(:disabled) {
  border-color: hsl(var(--primary) / 0.4);
  background-color: hsl(var(--primary) / 0.1);
  color: hsl(var(--primary));
  font-weight: 500;
}

.recepciones-agregar:not(:disabled):hover {
  border-color: hsl(var(--primary) / 0.6);
  background-color: hsl(var(--primary) / 0.2);
}
</style>
