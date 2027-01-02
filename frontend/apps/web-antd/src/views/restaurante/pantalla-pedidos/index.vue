<script lang="ts" setup>
import type { PanelRetiro } from './pedidos';

import { computed, onActivated, onBeforeUnmount, onDeactivated, onMounted, ref, watch } from 'vue';

import { IconifyIcon } from '@vben/icons';

import ControlSonido from '#/components/avisos-operativos/ControlSonido.vue';
import { nombreSistema } from '#/nombre-sistema';

import { paginar, separarOrdenes } from './pedidos';

const props = defineProps<{
  estado: 'cargando' | 'conectado' | 'desconectado';
  idSucursal: null | number;
  panel: null | PanelRetiro;
  sucursal: string;
}>();
const raiz = ref<HTMLElement>();
const completa = ref(false);
const sinPantallaCompleta = ref(false);
const turno = ref(0);
const pausa = ref(false);
const vigente = computed(() => props.estado === 'conectado' &&
  props.idSucursal !== null && props.panel?.idSucursal === props.idSucursal);
const filas = computed(() => separarOrdenes(vigente.value ? props.panel : null, props.idSucursal));
const claves = computed(() => vigente.value ? filas.value.listos.map(String) : null);
const grupos = computed(() => [
  { titulo: 'En preparación', icono: 'lucide:chef-hat', ...paginar(filas.value.preparando, turno.value) },
  { titulo: 'Listos para recoger', icono: 'lucide:circle-check', ...paginar(filas.value.listos, turno.value) },
]);
const varias = computed(() => grupos.value.some((grupo) => grupo.paginas > 1));
watch([() => props.idSucursal, vigente, varias], () => {
  turno.value = 0;
  pausa.value = false;
});

let reloj: number | undefined;
function sincronizar() {
  completa.value = document.fullscreenElement === raiz.value;
}
async function ampliar() {
  try {
    if (completa.value) await document.exitFullscreen();
    else await raiz.value?.requestFullscreen();
    sinPantallaCompleta.value = false;
  } catch {
    sinPantallaCompleta.value = true;
  }
}
function iniciar() {
  if (reloj !== undefined) return;
  document.addEventListener('fullscreenchange', sincronizar);
  sincronizar();
  reloj = window.setInterval(() => {
    if (varias.value && !pausa.value && !document.hidden) turno.value++;
  }, 8000);
}
function detener() {
  window.clearInterval(reloj);
  reloj = undefined;
  document.removeEventListener('fullscreenchange', sincronizar);
}
onMounted(iniciar);
onActivated(iniciar);
onDeactivated(detener);
onBeforeUnmount(detener);
</script>

<template>
  <section ref="raiz" class="retiro" aria-label="Retiro de pedidos">
    <header>
      <h1>{{ nombreSistema }} <span>· {{ sucursal }}</span></h1>
      <div class="acciones">
        <ControlSonido :key="idSucursal ?? 'sin-sucursal'" :claves="claves" />
        <button type="button" :aria-pressed="completa" @click="ampliar">
          <IconifyIcon icon="lucide:maximize" aria-hidden="true" />
          {{ completa ? 'Salir' : 'Pantalla completa' }}
        </button>
      </div>
    </header>
    <p v-if="sinPantallaCompleta" role="status">El navegador no permite ampliar la pantalla.</p>
    <p v-if="!vigente" class="espera" role="status">
      {{ estado === 'desconectado' ? 'Sin conexión. Consulta en caja.' : 'Actualizando pedidos…' }}
    </p>
    <div v-else class="columnas">
      <section v-for="grupo in grupos" :key="grupo.titulo" class="columna">
        <h2>
          <IconifyIcon :icon="grupo.icono" aria-hidden="true" />
          {{ grupo.titulo }}
        </h2>
        <ul v-if="grupo.visibles.length">
          <li v-for="numero in grupo.visibles" :key="numero">#{{ numero }}</li>
        </ul>
        <p v-else class="espera">Sin pedidos</p>
        <small v-if="grupo.paginas > 1">{{ grupo.pagina }} / {{ grupo.paginas }}</small>
      </section>
    </div>
    <footer v-if="varias">
      <button type="button" @click="pausa = !pausa">{{ pausa ? 'Reanudar' : 'Pausar rotación' }}</button>
      <button type="button" @click="turno++">Siguiente página</button>
    </footer>
  </section>
</template>

<style scoped>
.retiro {
  display: flex;
  min-height: 100%;
  flex-direction: column;
  gap: 2vmin;
  padding: 2vmin;
  overflow: auto;
  background: hsl(var(--background-deep));
  color: hsl(var(--foreground));
  font-variant-numeric: tabular-nums;
}
.retiro:fullscreen { width: 100%; height: 100%; }
header, footer, .acciones, button, h2 {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 10px;
}
header, footer, .acciones { flex-wrap: wrap; }
header { justify-content: space-between; }
h1, h2 { margin: 0; font-size: clamp(20px, 3.6vmin, 52px); font-weight: 800; }
h1 span { font-weight: 500; }
button { min-height: 44px; padding: 8px 12px; border: 1px solid hsl(var(--border)); border-radius: 12px; }
.columnas { display: grid; flex: 1; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 2vmin; }
.columna {
  display: flex;
  flex-direction: column;
  gap: 1.5vmin;
  padding: 2vmin;
  border-radius: 2vmin;
  background: hsl(var(--card));
  text-align: center;
}
.columna:last-child { background: hsl(var(--primary) / 12%); box-shadow: inset 0 0 0 3px hsl(var(--primary)); }
ul {
  display: grid;
  flex: 1;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  grid-template-rows: repeat(3, 1fr);
  gap: 1.5vmin;
  margin: 0;
  padding: 0;
  list-style: none;
}
li {
  display: grid;
  place-items: center;
  padding: 1vmin;
  border-radius: 1.5vmin;
  background: hsl(var(--muted));
  font-size: clamp(28px, 7vmin, 132px);
  font-weight: 800;
  overflow-wrap: anywhere;
}
.columna:last-child li { background: hsl(var(--primary)); color: var(--sistema-contraste, hsl(var(--primary-foreground))); }
.espera { margin: auto; font-size: clamp(18px, 3vmin, 56px); text-align: center; }
@media (prefers-reduced-motion: no-preference) {
  li { animation: entrada 250ms ease-out; }
  @keyframes entrada { from { opacity: 0; transform: translateY(6px); } }
}
@media (max-width: 720px) {
  .columnas { grid-template-columns: 1fr; }
  header { justify-content: center; }
}
</style>
