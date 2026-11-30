<script lang="ts" setup>
import type { ResultadosPublicos } from '#/api/resultados';

import { computed, onMounted, onUnmounted, ref, shallowRef, watch } from 'vue';
import { useRoute, useRouter } from 'vue-router';

import { IconifyIcon } from '@vben/icons';

import { obtenerResultadosPublicos } from '#/api/resultados';

defineOptions({ name: 'SemfaResultadosTv' });

/**
 * Pantalla de transmisión (TV): por categoría, solo puesto, proyecto,
 * institución y puntaje final. Nunca muestra notas por jurado, rúbrica ni
 * criterio (`GET /api/resultados/{id}/publico` ni siquiera las trae), para no
 * exponer a los jurados ante participantes y barras.
 *
 * Rota sola entre categorías (y páginas si no caben), se actualiza cuando un
 * jurado guarda y muestra «Preliminares» hasta que la evaluación se cierre.
 * Teclas: ← → cambiar, espacio pausar, F pantalla completa. Los controles
 * aparecen al mover el mouse.
 */

const route = useRoute();
const router = useRouter();
const idActividad = computed<number | undefined>(() => {
  const q = Number(route.query.actividad);
  return Number.isFinite(q) && q > 0 ? q : undefined;
});

const datos = shallowRef<null | ResultadosPublicos>(null);
const error = ref(false);

async function cargar() {
  const id = idActividad.value;
  if (id === undefined) return;
  try {
    const nuevo = await obtenerResultadosPublicos(id);
    if (id === idActividad.value) {
      datos.value = nuevo;
      error.value = false;
    }
  } catch {
    error.value = true;
  }
}

watch(idActividad, () => cargar(), { immediate: true });
// El enlace público no necesita sesión; consulta cambios cada cinco segundos.
const respaldo = setInterval(cargar, 5_000);

// ------------------------------------------------------------------ ajustes (se recuerdan en este navegador)

interface Ajustes {
  claro: boolean;
  filas: number;
  segundos: number;
  top: number;
}

const AJUSTES_POR_DEFECTO: Ajustes = { claro: false, filas: 8, segundos: 12, top: 0 };

function leerAjustes(): Ajustes {
  try {
    return { ...AJUSTES_POR_DEFECTO, ...JSON.parse(localStorage.getItem('semfa-tv') ?? '{}') };
  } catch {
    return { ...AJUSTES_POR_DEFECTO };
  }
}

const ajustes = ref<Ajustes>(leerAjustes());
watch(
  ajustes,
  (v) => {
    try {
      localStorage.setItem('semfa-tv', JSON.stringify(v));
    } catch {
      // Sin almacenamiento: solo no se recuerda.
    }
  },
  { deep: true },
);

// ------------------------------------------------------------------ diapositivas

interface Diapositiva {
  categoria: ResultadosPublicos['categorias'][number];
  filas: ResultadosPublicos['categorias'][number]['posiciones'];
  pagina: number;
  paginas: number;
}

const diapositivas = computed<Diapositiva[]>(() => {
  const lista: Diapositiva[] = [];
  for (const c of datos.value?.categorias ?? []) {
    const posiciones = ajustes.value.top > 0 ? c.posiciones.filter((p) => p.puesto <= ajustes.value.top) : c.posiciones;
    if (posiciones.length === 0) {
      lista.push({ categoria: c, filas: [], pagina: 1, paginas: 1 });
      continue;
    }
    const paginas = Math.ceil(posiciones.length / ajustes.value.filas);
    for (let i = 0; i < paginas; i++) {
      lista.push({
        categoria: c,
        filas: posiciones.slice(i * ajustes.value.filas, (i + 1) * ajustes.value.filas),
        pagina: i + 1,
        paginas,
      });
    }
  }
  return lista;
});

const indice = ref(0);
const pausado = ref(true);
const modo = ref<'participante' | 'ranking'>('participante');
const idParticipante = ref<number>();
const actual = computed(() => diapositivas.value[Math.min(indice.value, diapositivas.value.length - 1)]);
const participantes = computed(() => actual.value?.categoria.posiciones ?? []);
const participante = computed(() => participantes.value.find((p) => p.idInscripcion === idParticipante.value)
  ?? participantes.value[0]);
const rankingDisponible = computed(() => !!actual.value && actual.value.categoria.inscritos > 0
  && actual.value.categoria.enEvaluacion === 0);
watch(participantes, (lista) => {
  if (!lista.some((p) => p.idInscripcion === idParticipante.value)) {
    idParticipante.value = lista[0]?.idInscripcion;
  }
});

/** Al recargar los datos se queda en la misma categoría y página. */
watch(diapositivas, (nuevas, anteriores) => {
  const antes = anteriores?.[indice.value];
  if (!antes) {
    const inicial = Number(route.query.categoria);
    const i = nuevas.findIndex((d) => d.categoria.idCategoria === inicial);
    indice.value = i === -1 ? 0 : i;
    return;
  }
  const i = nuevas.findIndex((d) => d.categoria.idCategoria === antes.categoria.idCategoria && d.pagina === antes.pagina);
  const misma = nuevas.findIndex((d) => d.categoria.idCategoria === antes.categoria.idCategoria);
  indice.value = i !== -1 ? i : misma !== -1 ? misma : 0;
});

const progreso = ref(0);
let ultimoTic = Date.now();
const tic = setInterval(() => {
  const ahora = Date.now();
  if (modo.value === 'ranking' && !pausado.value && diapositivas.value.length > 1) {
    progreso.value += (ahora - ultimoTic) / (ajustes.value.segundos * 1000);
    if (progreso.value >= 1) mover(1);
  }
  ultimoTic = ahora;
}, 100);

function mover(paso: number) {
  const n = diapositivas.value.length;
  if (n === 0) return;
  indice.value = (indice.value + paso + n) % n;
  progreso.value = 0;
}

function irACategoria(idCategoria: number) {
  const i = diapositivas.value.findIndex((d) => d.categoria.idCategoria === idCategoria);
  if (i !== -1) {
    indice.value = i;
    progreso.value = 0;
  }
}

// ------------------------------------------------------------------ controles

const controles = ref(true);
let ocultar: null | ReturnType<typeof setTimeout> = null;

function mostrarControles() {
  controles.value = true;
  if (ocultar) clearTimeout(ocultar);
  ocultar = setTimeout(() => (controles.value = false), 3500);
}

const raiz = ref<HTMLElement>();
const completa = ref(false);

function pantallaCompleta() {
  if (document.fullscreenElement) document.exitFullscreen();
  else raiz.value?.requestFullscreen?.();
}

function alCambiarPantalla() {
  completa.value = !!document.fullscreenElement;
}

function alTeclear(e: KeyboardEvent) {
  if (e.target instanceof HTMLSelectElement) return;
  if (e.key === 'ArrowRight') mover(1);
  else if (e.key === 'ArrowLeft') mover(-1);
  else if (e.key === ' ') {
    e.preventDefault();
    pausado.value = !pausado.value;
  } else if (e.key === 'f' || e.key === 'F') pantallaCompleta();
  else return;
  mostrarControles();
}

onMounted(() => {
  window.addEventListener('keydown', alTeclear);
  document.addEventListener('fullscreenchange', alCambiarPantalla);
  mostrarControles();
});

onUnmounted(() => {
  window.removeEventListener('keydown', alTeclear);
  document.removeEventListener('fullscreenchange', alCambiarPantalla);
  clearInterval(tic);
  clearInterval(respaldo);
  if (ocultar) clearTimeout(ocultar);
});

const hora = ref(new Date());
const reloj = setInterval(() => (hora.value = new Date()), 15_000);
onUnmounted(() => clearInterval(reloj));

const LOGO = `${import.meta.env.BASE_URL}logo_uap.png`;

/** Alto de cada fila: el espacio útil (~64 % de la pantalla) entre las filas elegidas. */
const altoFila = computed(() => `${(64 / ajustes.value.filas).toFixed(2)}vh`);

/**
 * Si todos los proyectos de la categoría son de la misma institución (en una
 * feria por carrera, la carrera ya está en el nombre de la categoría), no se
 * repite: el nombre del proyecto usa ese espacio y ocupa hasta dos líneas.
 */
const mismaInstitucion = computed(() => {
  const posiciones = actual.value?.categoria.posiciones ?? [];
  return posiciones.length > 1 && new Set(posiciones.map((p) => p.institucion ?? '')).size === 1;
});

function puntaje(v: number) {
  return v.toFixed(2);
}

function salir() {
  if (window.opener) window.close();
  else router.push({ name: 'SemfaReportes' });
}
</script>

<template>
  <div
    ref="raiz"
    :class="{ 'tv--claro': ajustes.claro, 'tv--sin-cursor': !controles }"
    class="tv"
    @mousemove="mostrarControles"
    @click="mostrarControles"
  >
    <!-- Cabecera -->
    <header class="tv__cabecera">
      <img :src="LOGO" alt="" class="tv__logo" />
      <div class="min-w-0 flex-1">
        <div class="tv__institucion">Universidad Amazónica de Pando</div>
        <div class="tv__actividad">{{ datos?.actividad.nombre ?? 'Resultados' }}</div>
      </div>
      <div class="tv__sello" :class="datos?.oficial ? 'tv__sello--oficial' : ''">
        {{ datos?.oficial ? 'Resultados oficiales' : 'Evaluación en curso' }}
      </div>
    </header>

    <!-- Diapositiva -->
    <main class="tv__cuerpo">
      <Transition mode="out-in" name="tv-cambio">
        <section v-if="actual" :key="`${actual.categoria.idCategoria}-${actual.pagina}`" class="tv__diapositiva">
          <div class="tv__titulo">
            <h1>{{ actual.categoria.nombre }}</h1>
            <span v-if="actual.paginas > 1" class="tv__pagina">{{ actual.pagina }} / {{ actual.paginas }}</span>
          </div>

          <div v-if="modo === 'participante' && participante" class="tv__participante">
            <div class="tv__participante-etiqueta">Evaluación del participante</div>
            <div class="tv__participante-nombre">{{ participante.nombre }}</div>
            <div v-if="participante.institucion" class="tv__participante-institucion">{{ participante.institucion }}</div>
            <div class="tv__participante-puntaje">{{ puntaje(participante.puntaje) }}
              <span>/ {{ actual.categoria.puntajeMaximo }}</span>
            </div>
            <div class="tv__participante-etiqueta">Promedio general de los jurados</div>
          </div>
          <div
            v-else-if="modo === 'ranking' && rankingDisponible && actual.filas.length > 0"
            :class="{ 'tv__tabla--sin-inst': mismaInstitucion }"
            :style="{ '--tv-alto': altoFila }"
            class="tv__tabla"
          >
            <div class="tv__fila tv__fila--cabecera">
              <span>Puesto</span>
              <span>Proyecto</span>
              <span class="text-right">Puntaje</span>
            </div>
            <div
              v-for="p in actual.filas"
              :key="`${p.puesto}-${p.nombre}`"
              :class="p.puesto <= 3 ? `tv__fila--podio tv__fila--p${p.puesto}` : ''"
              class="tv__fila"
            >
              <span class="tv__puesto">{{ p.puesto }}°</span>
              <span class="min-w-0">
                <span class="tv__proyecto">{{ p.nombre }}</span>
                <span v-if="p.institucion && !mismaInstitucion" class="tv__inst">{{ p.institucion }}</span>
              </span>
              <span class="tv__puntaje">{{ puntaje(p.puntaje) }}</span>
            </div>
          </div>
          <div v-else class="tv__vacio">
            <IconifyIcon class="size-16 opacity-50" icon="lucide:hourglass" />
            {{ modo === 'ranking' ? 'El ranking estará disponible al terminar toda la categoría' : 'Esperando una evaluación completa' }}
          </div>

          <div class="tv__nota">
            Puntaje sobre {{ actual.categoria.puntajeMaximo }} · promedio de los jurados
            <template v-if="actual.categoria.enEvaluacion > 0">
              · {{ actual.categoria.enEvaluacion }} proyecto(s) aún en evaluación
            </template>
          </div>
        </section>
        <section v-else class="tv__diapositiva tv__vacio">
          <IconifyIcon class="size-16 opacity-50" :icon="error ? 'lucide:wifi-off' : 'lucide:hourglass'" />
          {{ error ? 'Sin conexión con el servidor' : datos ? 'Aún no hay resultados para mostrar' : 'Cargando resultados…' }}
        </section>
      </Transition>
    </main>

    <!-- Pie: avance de la rotación -->
    <footer class="tv__pie">
      <div class="tv__puntos">
        <span
          v-for="(d, i) in diapositivas"
          :key="`${d.categoria.idCategoria}-${d.pagina}`"
          :class="{ 'is-activo': i === indice }"
        ></span>
      </div>
      <span class="tv__hora">{{ hora.toLocaleTimeString('es', { hour: '2-digit', minute: '2-digit' }) }}</span>
      <div class="tv__progreso"><span :style="{ width: `${Math.min(progreso, 1) * 100}%` }"></span></div>
    </footer>

    <!-- Controles (aparecen al mover el mouse; no salen en la transmisión si no se toca) -->
    <Transition name="tv-controles">
      <div v-show="controles" class="tv__controles" @click.stop>
        <select v-model="modo" title="Vista">
          <option value="participante">Participante</option>
          <option value="ranking">Ranking de categoría</option>
        </select>
        <select v-if="modo === 'participante'" v-model.number="idParticipante" title="Mostrar participante">
          <option v-for="p in participantes" :key="p.idInscripcion" :value="p.idInscripcion">{{ p.nombre }}</option>
        </select>
        <button title="Anterior (←)" type="button" @click="mover(-1)"><IconifyIcon icon="lucide:chevron-left" /></button>
        <button :title="pausado ? 'Reanudar (espacio)' : 'Pausar (espacio)'" type="button" @click="pausado = !pausado">
          <IconifyIcon :icon="pausado ? 'lucide:play' : 'lucide:pause'" />
        </button>
        <button title="Siguiente (→)" type="button" @click="mover(1)"><IconifyIcon icon="lucide:chevron-right" /></button>
        <select
          :value="actual?.categoria.idCategoria"
          title="Ir a la categoría"
          @change="irACategoria(Number(($event.target as HTMLSelectElement).value))"
        >
          <option v-for="c in datos?.categorias ?? []" :key="c.idCategoria" :value="c.idCategoria">{{ c.nombre }}</option>
        </select>
        <select v-model.number="ajustes.segundos" title="Tiempo por pantalla">
          <option v-for="s in [8, 12, 20, 30, 60]" :key="s" :value="s">{{ s }} s</option>
        </select>
        <select v-model.number="ajustes.filas" title="Filas por pantalla">
          <option v-for="f in [5, 6, 8, 10, 12]" :key="f" :value="f">{{ f }} filas</option>
        </select>
        <select v-model.number="ajustes.top" title="Cuántos puestos mostrar">
          <option :value="0">Todos</option>
          <option v-for="t in [3, 5, 10]" :key="t" :value="t">Top {{ t }}</option>
        </select>
        <button :title="ajustes.claro ? 'Fondo oscuro' : 'Fondo claro'" type="button" @click="ajustes.claro = !ajustes.claro">
          <IconifyIcon :icon="ajustes.claro ? 'lucide:moon' : 'lucide:sun'" />
        </button>
        <button :title="completa ? 'Salir de pantalla completa (F)' : 'Pantalla completa (F)'" type="button" @click="pantallaCompleta">
          <IconifyIcon :icon="completa ? 'lucide:minimize' : 'lucide:maximize'" />
        </button>
        <button title="Cerrar" type="button" @click="salir"><IconifyIcon icon="lucide:x" /></button>
      </div>
    </Transition>
  </div>
</template>

<style scoped>
.tv__participante {
  display: flex;
  flex: 1;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 2vh;
  text-align: center;
}
.tv__participante-etiqueta {
  color: var(--tv-suave);
  font-size: clamp(16px, 2.5vh, 30px);
  text-transform: uppercase;
  letter-spacing: .12em;
}
.tv__participante-nombre {
  max-width: 90vw;
  font-size: clamp(36px, 6vw, 100px);
  font-weight: 750;
  line-height: 1.1;
}
.tv__participante-institucion { color: var(--tv-suave); font-size: clamp(20px, 3vh, 40px); }
.tv__participante-puntaje {
  color: var(--tv-acento);
  font-size: clamp(80px, 14vw, 220px);
  font-weight: 800;
  font-variant-numeric: tabular-nums;
  line-height: 1;
}
.tv__participante-puntaje span { color: var(--tv-suave); font-size: .28em; font-weight: 400; }
.tv {
  --tv-fondo: #0b1424;
  --tv-panel: rgb(255 255 255 / 4%);
  --tv-linea: rgb(255 255 255 / 9%);
  --tv-texto: #f1f5f9;
  --tv-suave: #94a3b8;
  --tv-acento: #e2b552;
  --tv-plata: #cbd5e1;
  --tv-bronce: #d29a6a;

  position: relative;
  display: flex;
  flex-direction: column;
  width: 100vw;
  height: 100dvh;
  padding: 3.5vh 4.5vw 2.5vh;
  overflow: hidden;
  font-family: Inter, system-ui, sans-serif;
  color: var(--tv-texto);
  background: var(--tv-fondo);
}

.tv--claro {
  --tv-fondo: #f8fafc;
  --tv-panel: #fff;
  --tv-linea: #e2e8f0;
  --tv-texto: #0f172a;
  --tv-suave: #64748b;
  --tv-acento: #a16207;
  --tv-plata: #475569;
  --tv-bronce: #9a5b2b;
}

.tv--sin-cursor {
  cursor: none;
}

.tv__cabecera {
  display: flex;
  gap: 1.6vw;
  align-items: center;
  padding-bottom: 2vh;
  border-bottom: 1px solid var(--tv-linea);
}

.tv__logo {
  width: 7vh;
  height: 7vh;
  object-fit: contain;
}

.tv__institucion {
  font-size: 1.6vh;
  color: var(--tv-suave);
  text-transform: uppercase;
  letter-spacing: 0.12em;
}

.tv__actividad {
  overflow: hidden;
  font-size: 3vh;
  font-weight: 600;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.tv__sello {
  padding: 0.6vh 1.2vw;
  font-size: 1.6vh;
  font-weight: 600;
  color: var(--tv-suave);
  text-transform: uppercase;
  letter-spacing: 0.08em;
  white-space: nowrap;
  border: 1px solid var(--tv-linea);
  border-radius: 999px;
}

.tv__sello--oficial {
  color: var(--tv-acento);
  border-color: color-mix(in srgb, var(--tv-acento) 50%, transparent);
}

.tv__cuerpo {
  flex: 1;
  min-height: 0;
  padding-top: 2.5vh;
}

.tv__diapositiva {
  display: flex;
  flex-direction: column;
  height: 100%;
}

.tv__titulo {
  display: flex;
  gap: 1.5vw;
  align-items: baseline;
  margin-bottom: 2vh;
}

.tv__titulo h1 {
  margin: 0;
  font-size: 4.6vh;
  font-weight: 700;
  line-height: 1.1;
  color: var(--tv-texto);
}

.tv__pagina {
  font-size: 2vh;
  color: var(--tv-suave);
}

.tv__tabla {
  display: flex;
  flex: 1;
  flex-direction: column;
  gap: 0.9vh;
  min-height: 0;
}

.tv__fila {
  display: grid;
  flex-shrink: 0;
  grid-template-columns: 9vw minmax(0, 1fr) 14vw;
  gap: 2vw;
  align-items: center;
  height: calc(var(--tv-alto) - 0.9vh);
  padding: 0 1.6vw;
  background: var(--tv-panel);
  border: 1px solid var(--tv-linea);
  border-radius: 1vh;
}

.tv__fila--cabecera {
  height: auto;
  font-size: 1.5vh;
  color: var(--tv-suave);
  text-transform: uppercase;
  letter-spacing: 0.1em;
  background: none;
  border: 0;
}

.tv__puesto {
  font-size: min(calc(var(--tv-alto) * 0.46), 5.5vh);
  font-weight: 700;
  font-variant-numeric: tabular-nums;
  color: var(--tv-suave);
}

.tv__fila--p1 .tv__puesto {
  color: var(--tv-acento);
}

.tv__fila--p2 .tv__puesto {
  color: var(--tv-plata);
}

.tv__fila--p3 .tv__puesto {
  color: var(--tv-bronce);
}

.tv__fila--p1 {
  border-color: color-mix(in srgb, var(--tv-acento) 45%, transparent);
}

.tv__proyecto {
  display: block;
  overflow: hidden;
  font-size: min(calc(var(--tv-alto) * 0.36), 4.4vh);
  font-weight: 600;
  line-height: 1.2;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.tv__tabla--sin-inst .tv__proyecto {
  display: -webkit-box;
  font-size: min(calc(var(--tv-alto) * 0.3), 4vh);
  white-space: normal;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
}

.tv__inst {
  display: block;
  overflow: hidden;
  font-size: min(calc(var(--tv-alto) * 0.24), 2.6vh);
  color: var(--tv-suave);
  text-overflow: ellipsis;
  white-space: nowrap;
}

.tv__puntaje {
  font-size: min(calc(var(--tv-alto) * 0.5), 6vh);
  font-weight: 700;
  font-variant-numeric: tabular-nums;
  text-align: right;
}

.tv__fila--podio .tv__puntaje {
  color: var(--tv-texto);
}

.tv__nota {
  padding-top: 1.5vh;
  font-size: 1.6vh;
  color: var(--tv-suave);
}

.tv__vacio {
  display: flex;
  flex: 1;
  flex-direction: column;
  gap: 2vh;
  align-items: center;
  justify-content: center;
  font-size: 3vh;
  color: var(--tv-suave);
}

.tv__pie {
  position: relative;
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding-top: 1.6vh;
}

.tv__puntos {
  display: flex;
  flex-wrap: wrap;
  gap: 0.6vh;
}

.tv__puntos span {
  width: 0.9vh;
  height: 0.9vh;
  background: var(--tv-linea);
  border-radius: 999px;
  transition: all 0.3s;
}

.tv__puntos span.is-activo {
  width: 2.6vh;
  background: var(--tv-suave);
}

.tv__hora {
  font-size: 1.8vh;
  font-variant-numeric: tabular-nums;
  color: var(--tv-suave);
}

.tv__progreso {
  position: absolute;
  top: 0;
  right: 0;
  left: 0;
  height: 2px;
  background: var(--tv-linea);
}

.tv__progreso span {
  display: block;
  height: 100%;
  background: var(--tv-suave);
}

.tv__controles {
  position: absolute;
  right: 0;
  bottom: 6vh;
  left: 0;
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  align-items: center;
  justify-content: center;
  width: fit-content;
  max-width: 92vw;
  padding: 8px 10px;
  margin: 0 auto;
  font-size: 13px;
  color: #e2e8f0;
  background: rgb(15 23 42 / 92%);
  border: 1px solid rgb(255 255 255 / 12%);
  border-radius: 12px;
  box-shadow: 0 10px 30px rgb(0 0 0 / 35%);
}

.tv__controles button {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 34px;
  height: 34px;
  font-size: 18px;
  border-radius: 8px;
}

.tv__controles button:hover {
  background: rgb(255 255 255 / 10%);
}

.tv__controles select {
  height: 32px;
  max-width: 280px;
  padding: 0 6px;
  color: inherit;
  background: rgb(255 255 255 / 8%);
  border: 1px solid rgb(255 255 255 / 14%);
  border-radius: 8px;
}

.tv__controles select option {
  color: #0f172a;
}

.tv__controles label {
  display: inline-flex;
  gap: 6px;
  align-items: center;
  padding: 0 6px;
  white-space: nowrap;
}

.tv-cambio-enter-active,
.tv-cambio-leave-active {
  transition:
    opacity 0.45s ease,
    transform 0.45s ease;
}

.tv-cambio-enter-from {
  opacity: 0;
  transform: translateY(1.5vh);
}

.tv-cambio-leave-to {
  opacity: 0;
}

.tv-controles-enter-active,
.tv-controles-leave-active {
  transition: opacity 0.25s;
}

.tv-controles-enter-from,
.tv-controles-leave-to {
  opacity: 0;
}
</style>
