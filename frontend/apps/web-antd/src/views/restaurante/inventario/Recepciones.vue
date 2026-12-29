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

import { computed, h, nextTick, onMounted, ref, useId, watch } from 'vue';

import { IconifyIcon } from '@vben/icons';

import {
  Alert,
  Button,
  Card,
  Empty,
  Input,
  InputNumber,
  Modal,
  notification,
  Select,
  Spin,
  Table,
  Textarea,
  theme,
} from 'ant-design-vue';

import { listarUnidades } from '#/api/restaurante/catalogo';
import {
  listarRecepciones,
  opcionesFiltrosRecepciones,
  registrarRecepcion,
} from '#/api/restaurante/recepciones';
import { useSesionStore } from '#/store/sesion';
import { nuevaClaveIdempotencia } from '#/utils/idempotencia';
import { formatearCantidad, formatearFechaHora, intentar, requerir } from '#/utils/restaurante';

const props = defineProps<{ activa: boolean; articulos: Producto[] }>();
const emit = defineEmits<{ guardada: [] }>();
const sesion = useSesionStore();
const { token: tokensAntd } = theme.useToken();
const [notificaciones, Notificaciones] = notification.useNotification();
const puedeRecibir = computed(() => sesion.tiene('inventario.entradas'));
const puedeDespiezar = computed(() => puedeRecibir.value && sesion.tiene('cocina.preparar'));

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
let versionConfirmacion = 0;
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
  if (sucursal === null || !sesion.tiene('catalogos.consultar')) return;
  const lista = await intentar(() => listarUnidades(sucursal));
  if (lista && sucursal === sesion.idSucursal) unidades.value = lista;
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
  const id = origen.value ? idCampo('origen') : idCampo('articulo', filas.value[0]?.clave);
  document.getElementById(id)?.focus();
}

watch([modalVisible, cuerpoModal], ([visible, cuerpo]) => {
  if (visible && cuerpo) enfocarPrimerCampo();
}, { flush: 'post' });

async function solicitarCierre() {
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
  const clave = idCampo('confirmacion');
  const version = ++versionConfirmacion;
  const cerrar = () => {
    if (version === versionConfirmacion) notificaciones.destroy(clave);
  };
  notificaciones.success({
    btn: () => h(Button, { size: 'small', onClick: cerrar }, () => 'Cerrar'),
    class: 'notificacion-recepcion',
    description: () => h('span', {
      'aria-hidden': 'true',
      class: 'notificacion-recepcion-progreso',
      key: version,
      onAnimationend: cerrar,
    }),
    duration: 0,
    key: clave,
    message: titulo,
    placement: 'topRight',
    top: 64,
  });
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
  if (guardando.value || confirmarDescarte.value || !puedeRecibir.value || sucursal === null) return;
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

watch(() => sesion.idSucursal, () => {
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

    <component :is="Notificaciones" />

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
      :keyboard="!guardando"
      :mask-closable="false"
      wrap-class-name="modal-recepcion-insumos"
      width="800px"
      centered
      @cancel="solicitarCierre"
    >
      <template #title>
        <div class="flex min-h-8 items-center justify-between gap-4">
          <span class="text-base font-semibold">{{ origen ? 'Registrar despiece' : 'Recibir insumos' }}</span>
          <button
            type="button"
            class="cerrar-modal-recepcion"
            aria-label="Cerrar"
            title="Cerrar"
            :disabled="guardando"
            @click="solicitarCierre"
          >
            <IconifyIcon aria-hidden="true" class="size-5" icon="lucide:x" />
          </button>
        </div>
      </template>
      <div ref="cuerpoModal" class="space-y-4">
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
            <label class="grid min-w-0 gap-1">
              <span>{{ origen ? 'Pieza obtenida' : 'Artículo recibido' }}</span>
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
            </label>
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
        <div v-if="confirmarDescarte" class="space-y-3">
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
:global(.ant-notification-notice.notificacion-recepcion) {
  overflow: hidden;
  border-inline-start: 4px solid hsl(var(--success));
}

:global(.notificacion-recepcion-progreso) {
  position: absolute;
  inset: auto 0 0;
  height: 3px;
  background-color: hsl(var(--success));
  animation: recepcion-confirmacion-tiempo 5s linear forwards;
  transform-origin: left;
}

:global(.notificacion-recepcion:hover .notificacion-recepcion-progreso),
:global(.notificacion-recepcion:focus-within .notificacion-recepcion-progreso) {
  animation-play-state: paused;
}

@media (prefers-reduced-motion: reduce) {
  :global(.notificacion-recepcion-progreso) {
    animation-timing-function: steps(1, end);
  }
}

@keyframes recepcion-confirmacion-tiempo {
  to { transform: scaleX(0); }
}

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
  border: 1px solid hsl(var(--border));
  border-radius: 50%;
  background: hsl(var(--background));
  color: hsl(var(--foreground));
}

.cerrar-modal-recepcion:hover:not(:disabled) {
  border-color: hsl(var(--foreground));
  background: hsl(var(--accent));
}

.cerrar-modal-recepcion:focus-visible {
  outline: 2px solid hsl(var(--primary));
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
