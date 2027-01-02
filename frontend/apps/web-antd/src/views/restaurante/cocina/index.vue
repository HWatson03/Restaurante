<script lang="ts" setup>
import type { EstadoCocina } from '#/api/restaurante/cocina';

import { computed, onActivated, onDeactivated, onMounted, onUnmounted, ref, watch } from 'vue';
import { useRouter } from 'vue-router';

import { IconifyIcon } from '@vben/icons';

import { Alert, Button, Card } from 'ant-design-vue';

import * as apiCatalogo from '#/api/restaurante/catalogo';
import { estadoCocina } from '#/api/restaurante/cocina';
import { suscribirEventosCocina } from '#/api/restaurante/cocina-eventos';
import EncabezadoOperacion from '#/components/encabezado-operacion.vue';
import { useSesionStore } from '#/store/sesion';
import { paginasSiguientes } from '#/utils/paginacion';
import { usePestanaActiva } from '#/utils/pestana-activa';
import { intentar } from '#/utils/restaurante';
import CocinaViva from '#/views/restaurante/ventas/CocinaViva.vue';
import DialogoVentas from '#/views/restaurante/ventas/DialogoVentas.vue';

defineOptions({ name: 'Cocina' });

const router = useRouter();
const sesion = useSesionStore();
const pestanaActiva = usePestanaActiva();

type SeccionCocina = 'cocina' | 'pendientes';
const seccion = ref<SeccionCocina>('cocina');

const cocina = ref<EstadoCocina>();
const cocinaEnVivo = ref(false);
const desactualizada = ref(false);
const actualizando = ref(false);
const ultimaConsulta = ref<null | number>(null);
const ficha = ref('');

const productos = ref<apiCatalogo.Producto[]>([]);
const insumos = ref<apiCatalogo.Producto[]>([]);

const accesoCocina = computed(() => sesion.tiene('cocina.consultar'));
const puedeConsultarMenu = computed(() => sesion.tiene('menu.consultar'));
const cuentaPendientes = computed(
  () => new Set(cocina.value?.pendientes.map((p) => p.id_despacho)).size,
);

const TIPOS_VENDIBLES = new Set(['COMBO', 'EXTRA', 'PLATO', 'PRODUCTO']);

let versionConsulta = 0;
let versionCatalogo = 0;
let reloj: number | undefined;
let detenerSse: (() => void) | null = null;

async function todosLosProductos(sucursal: number): Promise<apiCatalogo.Producto[]> {
  const todos: apiCatalogo.Producto[] = [];
  const primera = await apiCatalogo.listarProductos({
    idSucursal: sucursal,
    pagina: 0,
    tamano: 100,
  });
  if (!primera) return todos;
  todos.push(...primera.contenido);
  for (const pagina of paginasSiguientes(primera.pagina, primera.totalPaginas)) {
    const res = await apiCatalogo.listarProductos({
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

async function cargarCatalogo() {
  const id = sesion.idSucursal;
  if (id === null || !puedeConsultarMenu.value) {
    productos.value = [];
    insumos.value = [];
    return;
  }
  const version = ++versionCatalogo;
  const todos = await intentar(() => todosLosProductos(id));
  if (id !== sesion.idSucursal || version !== versionCatalogo) return;
  insumos.value = (todos ?? []).filter(
    (p) => p.tipo === 'INSUMO' && p.activo && !p.archivado,
  );
  productos.value = (todos ?? []).filter(
    (p) =>
      p.activo && !p.archivado && !p.agotado && TIPOS_VENDIBLES.has(p.tipo),
  );
}

async function actualizarCocina() {
  const id = sesion.idSucursal;
  if (!accesoCocina.value || id === null) return;
  const orden = ++versionConsulta;
  actualizando.value = true;
  try {
    const datos = await intentar(() => estadoCocina(id));
    if (orden !== versionConsulta || id !== sesion.idSucursal) return;
    desactualizada.value = !datos;
    if (datos) {
      cocina.value = datos;
      ultimaConsulta.value = Date.now();
    }
  } finally {
    if (orden === versionConsulta) actualizando.value = false;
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

function irACobrarEnVentas() {
  if (sesion.tiene('ventas.consultar')) {
    void router.push('/ventas');
  }
}

function imprimir() {
  window.print();
}

watch(
  () => sesion.idSucursal,
  () => {
    cocina.value = undefined;
    ultimaConsulta.value = null;
    desactualizada.value = false;
    actualizando.value = false;
    ficha.value = '';
    productos.value = [];
    insumos.value = [];
    versionConsulta += 1;
    void actualizarCocina();
    if (pestanaActiva.value) conectarSseCocina();
    void cargarCatalogo();
  },
);

onMounted(() => {
  iniciarActualizacion();
  void cargarCatalogo();
});
onActivated(iniciarActualizacion);
onDeactivated(pausar);
onUnmounted(pausar);
</script>

<template>
  <div class="cocina-vista space-y-4">
    <EncabezadoOperacion
      titulo="Cocina"
      icono="lucide:chef-hat"
      detalle="Controla las tandas, existencias preparadas y pedidos pendientes."
    />

    <div class="navegacion-cocina" role="group" aria-label="Vistas de cocina">
      <Button
        class="boton-seccion"
        :class="{ 'seccion-activa': seccion === 'cocina' }"
        :aria-pressed="seccion === 'cocina'"
        @click="seccion = 'cocina'"
      >
        <template #icon>
          <IconifyIcon icon="lucide:chef-hat" class="size-5 shrink-0" aria-hidden="true" />
        </template>
        <span>Cocina en vivo</span>
      </Button>
      <Button
        class="boton-seccion"
        :class="{ 'seccion-activa': seccion === 'pendientes' }"
        :aria-pressed="seccion === 'pendientes'"
        @click="seccion = 'pendientes'"
      >
        <template #icon>
          <IconifyIcon icon="lucide:clipboard-list" class="size-5 shrink-0" aria-hidden="true" />
        </template>
        <span>Pendientes</span>
        <span class="contador-pendientes">{{ cuentaPendientes }}</span>
      </Button>
    </div>

    <Teleport to="body">
      <pre v-if="pestanaActiva && ficha" id="ficha-cocina">{{ ficha }}</pre>
    </Teleport>

    <Alert
      v-if="desactualizada && accesoCocina"
      type="warning"
      show-icon
      message="La disponibilidad de cocina no está actualizada."
      description="Actualiza el estado antes de confirmar piezas o entregas."
    >
      <template #action>
        <Button size="small" :loading="actualizando" :disabled="actualizando" @click="actualizarCocina">
          Actualizar
        </Button>
      </template>
    </Alert>

    <CocinaViva
      v-if="cocina && accesoCocina"
      :key="sesion.idSucursal ?? 0"
      :datos="cocina"
      :insumos="insumos"
      :productos="productos"
      :pendientes="seccion === 'pendientes'"
      :en-vivo="cocinaEnVivo"
      :actualizando="actualizando"
      :ultima-consulta="ultimaConsulta"
      :desactualizada="desactualizada"
      @actualizar="actualizarCocina"
      @cobrar="irACobrarEnVentas"
      @imprimir="(texto) => (ficha = texto)"
    />
    <Card v-else>
      <div class="estado-vacio">
        <IconifyIcon icon="lucide:chef-hat" class="size-10 text-muted-foreground" aria-hidden="true" />
        <p>Consulta el estado de cocina para continuar.</p>
        <Button :loading="actualizando" :disabled="actualizando" @click="actualizarCocina">
          Cargar cocina
        </Button>
      </div>
    </Card>

    <DialogoVentas
      :abierto="pestanaActiva && !!ficha"
      titulo="Ficha de reserva"
      confirmar-texto="Imprimir ficha"
      @cerrar="ficha = ''"
      @confirmar="imprimir"
    >
      <pre class="whitespace-pre-wrap rounded-lg bg-muted/40 p-4 text-sm">{{ ficha }}</pre>
    </DialogoVentas>
  </div>
</template>

<style scoped>
.navegacion-cocina {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(min(100%, 180px), 1fr));
  gap: 8px;
  padding: 8px;
  border: 1px solid hsl(var(--border));
  border-radius: 14px;
  background: hsl(var(--background));
}

.navegacion-cocina .boton-seccion {
  display: flex;
  min-width: 0;
  height: auto;
  min-height: 48px;
  align-items: center;
  justify-content: center;
  gap: 8px;
  padding: 10px 12px;
  border: 1px solid hsl(var(--border));
  border-radius: 10px;
  color: hsl(var(--foreground));
  background: hsl(var(--muted) / 35%);
  font-weight: 600;
  white-space: normal;
}

.navegacion-cocina .boton-seccion > span {
  margin-inline-start: 0;
}

.navegacion-cocina .boton-seccion:not(:disabled):hover {
  border-color: hsl(var(--primary));
  color: hsl(var(--primary));
  background: hsl(var(--primary) / 8%);
}

.navegacion-cocina .seccion-activa,
.navegacion-cocina .seccion-activa:not(:disabled):hover {
  border-color: hsl(var(--primary));
  color: hsl(var(--primary-foreground));
  background: hsl(var(--primary));
  box-shadow: 0 2px 6px hsl(var(--primary) / 20%);
}

.contador-pendientes {
  display: inline-flex;
  min-width: 24px;
  height: 24px;
  flex-shrink: 0;
  align-items: center;
  justify-content: center;
  padding-inline: 6px;
  border: 1px solid hsl(var(--primary) / 25%);
  border-radius: 999px;
  color: hsl(var(--primary));
  background: hsl(var(--primary) / 10%);
  font-size: 12px;
  font-weight: 700;
}

.seccion-activa .contador-pendientes {
  border-color: currentColor;
  color: inherit;
  background: transparent;
}

.estado-vacio {
  display: flex;
  min-height: 200px;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 12px;
  color: hsl(var(--muted-foreground));
  text-align: center;
}

#ficha-cocina {
  display: none;
}
</style>

<style>
@media print {
  body:has(> #ficha-cocina) > :not(#ficha-cocina) {
    display: none !important;
  }

  #ficha-cocina {
    display: block !important;
    color: black;
    background: white;
    white-space: pre-wrap;
    overflow-wrap: anywhere;
    font: 12px monospace;
    max-width: 72mm;
  }
}
</style>
