<script lang="ts" setup>
import type { Producto, Unidad } from '#/api/restaurante/catalogo';
import type { Receta } from '#/api/restaurante/recetas';
import type { LineaReceta } from '#/utils/recetas';

import { computed, onMounted, ref } from 'vue';

import {
  Alert,
  Button,
  InputNumber,
  message,
  Modal,
  Select,
  Spin,
  Textarea,
} from 'ant-design-vue';

import { listarProductos, listarUnidades } from '#/api/restaurante/catalogo';
import { crearVersionReceta, listarRecetas } from '#/api/restaurante/recetas';
import { useSesionStore } from '#/store/sesion';
import { paginasSiguientes } from '#/utils/paginacion';
import { validarComponentes } from '#/utils/recetas';
import { intentar, requerir } from '#/utils/restaurante';

const props = defineProps<{
  idProducto: number;
  idSucursal: number;
  nombre: string;
  nueva?: boolean;
  objetivos: { idVariante: null | number; nombre: string }[];
  open: boolean;
}>();

const emit = defineEmits<{
  cerrar: [];
  guardada: [receta: Receta];
}>();

const sesion = useSesionStore();
const objetivo = ref(props.objetivos.length === 1 ? props.objetivos[0] : undefined);
const seleccion = ref<number>();
const receta = ref<null | Receta>(null);
const insumos = ref<Producto[]>([]);
const unidades = ref<Unidad[]>([]);
const lineas = ref<LineaReceta[]>([]);
const instrucciones = ref('');
const cargando = ref(false);
const errorCarga = ref(false);
const guardando = ref(false);
const cerrando = ref(false);
const resultado = ref<Receta>();

const puedeGuardar = computed(() =>
  sesion.tiene(receta.value ? 'recetas.editar' : 'recetas.crear'),
);
const opcionesInsumo = computed(() =>
  insumos.value.map((insumo) => ({ label: insumo.nombre, value: insumo.idProducto })),
);

async function listarInsumos() {
  const consultar = (pagina: number) =>
    listarProductos({ idSucursal: props.idSucursal, pagina, tamano: 100 });
  const primera = await consultar(0);
  const productos = [...primera.contenido];
  for (const pagina of paginasSiguientes(primera.pagina, primera.totalPaginas)) {
    const siguiente = await consultar(pagina);
    productos.push(...siguiente.contenido);
    if (siguiente.ultima) break;
  }
  return productos.filter(
    (p) => p.tipo === 'INSUMO' && p.activo && !p.archivado && p.idUnidadBase !== null,
  );
}

function agregarLinea() {
  lineas.value.push({ cantidad: undefined, idProductoInsumo: undefined });
}

function nombreUnidad(idProducto?: number) {
  const insumo = insumos.value.find((i) => i.idProducto === idProducto);
  return (
    unidades.value.find((u) => u.idUnidadMedida === insumo?.idUnidadBase)?.nombre ??
    receta.value?.componentes.find((c) => c.idProductoInsumo === idProducto)?.unidad ??
    ''
  );
}

async function cargar() {
  const destino = objetivo.value;
  if (!destino || cargando.value || sesion.idSucursal !== props.idSucursal) return;
  cargando.value = true;
  errorCarga.value = false;
  const datos = await intentar(() =>
    Promise.all([
      listarInsumos(),
      sesion.tiene('catalogos.consultar')
        ? intentar(() => listarUnidades(props.idSucursal))
        : Promise.resolve(undefined),
      props.nueva
        ? Promise.resolve([])
        : listarRecetas(props.idSucursal, props.idProducto, destino.idVariante ?? undefined),
    ]),
  );
  cargando.value = false;
  if (!datos || sesion.idSucursal !== props.idSucursal) {
    errorCarga.value = true;
    return;
  }
  const [ingredientes, medidas, historial] = datos;
  insumos.value = ingredientes;
  unidades.value = medidas ?? [];
  receta.value = historial[0] ?? null;
  instrucciones.value = receta.value?.instrucciones ?? '';
  lineas.value = (receta.value?.componentes ?? []).map((c) => ({
    cantidad: c.cantidad,
    idProductoInsumo: c.idProductoInsumo,
  }));
  if (lineas.value.length === 0) agregarLinea();
}

async function confirmar() {
  if (!objetivo.value) {
    objetivo.value = props.objetivos.find((opcion) => opcion.idVariante === seleccion.value);
    await cargar();
    return;
  }
  if (
    cargando.value || errorCarga.value || guardando.value ||
    !puedeGuardar.value || sesion.idSucursal !== props.idSucursal
  ) return;

  const error = validarComponentes(lineas.value);
  if (error) {
    message.warning(error);
    return;
  }

  const idVarianteProducto = objetivo.value.idVariante;
  const componentes = lineas.value.map((linea) => ({
    cantidad: requerir(linea.cantidad),
    idProductoInsumo: requerir(linea.idProductoInsumo),
  }));
  guardando.value = true;
  const guardada = await intentar(() =>
    crearVersionReceta(props.idSucursal, props.idProducto, {
      componentes,
      idVarianteProducto,
      instrucciones: instrucciones.value.trim() || null,
    }),
  );
  guardando.value = false;
  if (guardada && sesion.idSucursal === props.idSucursal) {
    message.success(`Receta guardada como versión ${guardada.numeroVersion}`);
    resultado.value = guardada;
    cerrar();
  }
}

function cerrar() {
  if (guardando.value) return;
  cerrando.value = true;
  if (!props.open) finalizarCierre();
}

function finalizarCierre() {
  if (!cerrando.value) return;
  if (resultado.value) emit('guardada', resultado.value);
  else emit('cerrar');
}

onMounted(() => void cargar());
</script>

<template>
  <Modal
    :open="open && !cerrando"
    :title="`Receta · ${objetivo?.nombre ?? nombre}`"
    :after-close="finalizarCierre"
    :confirm-loading="guardando"
    :closable="!guardando"
    :keyboard="!guardando"
    :mask-closable="false"
    :ok-button-props="{
      disabled: objetivo
        ? cargando || errorCarga || !puedeGuardar || insumos.length === 0
        : seleccion === undefined,
    }"
    :cancel-button-props="{ disabled: guardando }"
    :ok-text="!objetivo ? 'Continuar' : receta ? 'Guardar nueva versión' : 'Guardar receta'"
    cancel-text="Cancelar"
    width="760px"
    centered
    @ok="confirmar"
    @cancel="cerrar"
  >
    <label v-if="!objetivo" class="grid gap-1.5">
      <span>Variante</span>
      <Select
        v-model:value="seleccion"
        :options="objetivos.map((o) => ({ label: o.nombre, value: o.idVariante ?? undefined }))"
        placeholder="Seleccione una variante"
      />
    </label>
    <div v-else-if="cargando" class="grid justify-center py-8">
      <Spin tip="Cargando receta e insumos" />
    </div>
    <div v-else-if="errorCarga" class="space-y-3">
      <Alert type="error" show-icon message="No se pudo cargar la receta o los insumos." />
      <Button @click="cargar">Reintentar</Button>
    </div>
    <div v-else class="space-y-4">
      <Alert
        v-if="!puedeGuardar"
        type="info"
        show-icon
        message="No tiene permiso para guardar esta receta."
      />
      <Alert
        v-if="receta"
        type="info"
        show-icon
        :message="`Versión actual: ${receta.numeroVersion}. Al guardar se conservará en el historial.`"
      />
      <Alert
        v-if="!insumos.length"
        type="warning"
        show-icon
        message="Para crear una receta, necesitas un insumo activo con unidad base."
      />
      <template v-else>
        <div
          v-for="(linea, indice) in lineas"
          :key="indice"
          class="grid items-end gap-2 rounded-md border border-border p-3 sm:grid-cols-[minmax(0,1fr)_10rem_auto]"
        >
          <label class="grid min-w-0 gap-1">
            <span>Insumo</span>
            <Select
              v-model:value="linea.idProductoInsumo"
              :options="opcionesInsumo"
              :disabled="guardando"
              show-search
              option-filter-prop="label"
              placeholder="Seleccione un insumo"
            />
          </label>
          <label class="grid gap-1">
            <span>
              Cantidad
              <template v-if="nombreUnidad(linea.idProductoInsumo)">
                · {{ nombreUnidad(linea.idProductoInsumo) }}
              </template>
            </span>
            <InputNumber
              v-model:value="linea.cantidad"
              :disabled="guardando"
              :min="0.000001"
              :precision="6"
              style="width: 100%"
            />
          </label>
          <Button danger :disabled="guardando" @click="lineas.splice(indice, 1)">
            Quitar
          </Button>
        </div>
        <Button type="dashed" block :disabled="guardando || lineas.length >= 100" @click="agregarLinea">
          Agregar insumo
        </Button>
        <p class="text-sm text-muted-foreground">Cantidades por porción. Hasta 6 decimales.</p>
        <label class="grid gap-1.5">
          <span>Preparación (opcional)</span>
          <Textarea v-model:value="instrucciones" :disabled="guardando" :maxlength="2000" :rows="3" />
        </label>
      </template>
    </div>
  </Modal>
</template>
