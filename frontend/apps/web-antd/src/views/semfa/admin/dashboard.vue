<script lang="ts" setup>
import type { ColumnsType } from 'ant-design-vue/es/table';

import type {
  DashboardEvaluacion,
  DashboardFila,
  DashboardNota,
  EstadoEvaluacion,
} from '#/api/dashboard-evaluacion';
import type { PdfResultados } from '#/api/resultados';

import { computed, ref, shallowRef, watch } from 'vue';
import { useRouter } from 'vue-router';

import { Page } from '@vben/common-ui';
import { IconifyIcon } from '@vben/icons';

import { Button, Card, Dropdown, Input, Menu, Segmented, Select, Table, Tooltip } from 'ant-design-vue';

import { obtenerDashboard } from '#/api/dashboard-evaluacion';
import { obtenerPdfResultados, PDF_RESULTADOS } from '#/api/resultados';
import SemfaAvatar from '#/components/semfa/semfa-avatar.vue';
import SemfaEstadoEvaluacion from '#/components/semfa/semfa-estado-evaluacion.vue';
import { useActividadTrabajo } from '#/composables/useActividadTrabajo';
import { useDashboardSse } from '#/composables/useDashboardSse';
import { useTablaLocal } from '#/composables/useTablaLocal';
import { inicialesDeNombre, limpiarEspacios, normalizarTexto, tiempoTranscurrido } from '#/utils/formato';

defineOptions({ name: 'SemfaPanelEvaluacion' });

/**
 * Panel del administrador: monitoreo en vivo de la evaluación de una actividad.
 * Migra `vista-admin.html` («Dashboard de Evaluación»), que leía
 * `/api/admin/concurso/**` sin autenticación.
 */

/** La actividad es la de trabajo, elegida en la barra superior. */
const {
  actividad: actividadTrabajo,
  cargada: actividadesCargadas,
  idActividad,
  nombreActividad,
  store: trabajo,
} = useActividadTrabajo();
const datos = shallowRef<DashboardEvaluacion | null>(null);
const cargando = ref(false);
const actualizado = ref<Date>();
/** Inscripciones con evaluaciones nuevas en la última actualización en vivo. */
const recientes = ref(new Set<number>());
const descargando = ref<string>();

type Vista = 'categoria' | 'general';
const vista = ref<Vista>('categoria');
const idCategoria = ref<number>();
const filtroEstado = ref<'' | EstadoEvaluacion>('');
const filtroCatParticipante = ref<string>();

// ------------------------------------------------------------------ carga

let quitarResaltado: null | ReturnType<typeof setTimeout> = null;

/** `enVivo`: la pide el stream; no muestra el spinner y resalta lo que cambió. */
async function cargar(enVivo = false) {
  const id = idActividad.value;
  if (id === undefined) return;
  if (!enVivo) cargando.value = true;
  try {
    const previo = datos.value;
    const nuevo = await obtenerDashboard(id);
    if (id !== idActividad.value) return;
    if (enVivo && previo?.actividad.idActividad === id) {
      const antes = new Map(
        previo.categorias.flatMap((c) => c.filas).map((f) => [f.idInscripcion, f.evaluacionesHechas]),
      );
      recientes.value = new Set(
        nuevo.categorias
          .flatMap((c) => c.filas)
          .filter((f) => antes.get(f.idInscripcion) !== f.evaluacionesHechas)
          .map((f) => f.idInscripcion),
      );
      if (quitarResaltado) clearTimeout(quitarResaltado);
      quitarResaltado = setTimeout(() => (recientes.value = new Set()), 6000);
    }
    datos.value = nuevo;
    actualizado.value = new Date();
    if (!nuevo.categorias.some((c) => c.idCategoria === idCategoria.value)) {
      idCategoria.value = nuevo.categorias[0]?.idCategoria;
    }
  } catch {
    // El interceptor ya avisó del error.
  } finally {
    cargando.value = false;
  }
}

watch(
  idActividad,
  (id) => {
    if (id === undefined) return;
    datos.value = null;
  idCategoria.value = undefined;
    filtroCatParticipante.value = undefined;
    cargar();
  },
  { immediate: true },
);

const { conectado } = useDashboardSse(idActividad, () => cargar(true));


// ------------------------------------------------------------------ derivados

const categorias = computed(() => datos.value?.categorias ?? []);
const categoria = computed(() => categorias.value.find((c) => c.idCategoria === idCategoria.value));
const resumen = computed(() => datos.value?.resumen);
const rankingCompleto = computed(() => categorias.value.length > 0 && categorias.value.every(
  (c) => c.proyectos > 0 && c.completos === c.proyectos,
));


function porcentaje(parte: number, total: number) {
  return total > 0 ? Math.round((parte * 100) / total) : 0;
}

interface FilaVista extends DashboardFila {
  categoriaNombre: string;
  idCategoria: number;
  proyectoTexto: string;
  rubricas: number;
}

const todasLasFilas = computed<FilaVista[]>(() =>
  categorias.value.flatMap((c) =>
    c.filas.map((f) => ({
      ...f,
      categoriaNombre: c.nombre,
      idCategoria: c.idCategoria,
      proyectoTexto: limpiarEspacios(f.proyecto) || '—',
      rubricas: c.rubricas,
    })),
  ),
);

/** Categorías de participante (Infantil, Juvenil…) para filtrar la vista general. */
const opcionesCatParticipante = computed(() => {
  const conteo = new Map<string, number>();
  for (const f of todasLasFilas.value) {
    const nombre = f.categoriaParticipante ?? 'Sin categoría';
    conteo.set(nombre, (conteo.get(nombre) ?? 0) + 1);
  }
  return [...conteo.entries()]
    .sort(([a], [b]) => a.localeCompare(b, 'es'))
    .map(([nombre, total]) => ({ nombre, total }));
});

/** Filas de la vista antes del filtro de estado (base de sus contadores). */
const filasVista = computed<FilaVista[]>(() => {
  if (vista.value === 'categoria') {
    return todasLasFilas.value.filter((f) => f.idCategoria === idCategoria.value);
  }
  const lista = filtroCatParticipante.value
    ? todasLasFilas.value.filter(
        (f) => (f.categoriaParticipante ?? 'Sin categoría') === filtroCatParticipante.value,
      )
    : todasLasFilas.value;
  return lista;
});

const ESTADOS: Record<EstadoEvaluacion, { clase: string; icono: string; texto: string }> = {
  COMPLETO: { clase: 'semfa-estado--ok', icono: 'lucide:circle-check', texto: 'Completo' },
  EN_PROCESO: { clase: 'semfa-estado--proceso', icono: 'lucide:loader', texto: 'En proceso' },
  SIN_INICIAR: { clase: 'semfa-estado--pendiente', icono: 'lucide:circle-dashed', texto: 'Sin iniciar' },
  SIN_JURADOS: { clase: 'semfa-estado--error', icono: 'lucide:user-x', texto: 'Sin jurados' },
};

const conteoEstados = computed(() => {
  const conteo: Record<EstadoEvaluacion, number> = {
    COMPLETO: 0,
    EN_PROCESO: 0,
    SIN_INICIAR: 0,
    SIN_JURADOS: 0,
  };
  for (const f of filasVista.value) conteo[f.estado]++;
  return conteo;
});

const filasFiltradas = computed(() =>
  filtroEstado.value ? filasVista.value.filter((f) => f.estado === filtroEstado.value) : filasVista.value,
);

const { alCambiarTabla, busqueda, filtrados, paginacion } = useTablaLocal(filasFiltradas, {
  camposBusqueda: ['proyectoTexto', 'institucion', 'categoriaNombre'],
});

// ------------------------------------------------------------------ tabla

function nombreCorto(nombre: string) {
  const partes = nombre.split(' ').filter(Boolean);
  return partes.length > 1 ? `${partes[0]} ${partes[1]![0]}.` : nombre;
}

const columnasJurado = computed(() => (vista.value === 'categoria' ? (categoria.value?.jurados ?? []) : []));

const columnas = computed<ColumnsType<FilaVista>>(() => [
  { dataIndex: 'proyectoTexto', ellipsis: true, key: 'proyecto', title: 'Proyecto' },
  ...(vista.value === 'general'
    ? [{ dataIndex: 'categoriaNombre', ellipsis: true, key: 'categoria', title: 'Categoría', width: 230 }]
    : []),
  ...columnasJurado.value.map((j) => ({
    align: 'center' as const,
    key: `j-${j.idJurado}`,
    title: j.nombre,
    width: 96,
  })),
  { align: 'right', key: 'promedio', title: 'Promedio', width: 92 },
  { key: 'estado', title: 'Estado', width: 150 },
  { align: 'center', key: 'acciones', title: 'Informe', width: 80 },
]);

const anchoTabla = computed(() => 736 + columnasJurado.value.length * 96 + (vista.value === 'general' ? 230 : 0));

/** Nota del jurado de la columna `j-<id>` para esa fila. */
function notaCelda(fila: Record<string, any>, clave: unknown): DashboardNota | undefined {
  const idJurado = Number(String(clave).slice(2));
  return (fila as FilaVista).notas.find((n) => n.idJurado === idJurado);
}

function textoNota(fila: FilaVista, nota: DashboardNota) {
  return nota.completa
    ? 'Todas las rúbricas llenadas'
    : `Lleva ${nota.rubricas} de ${fila.rubricas} rúbricas (no cuenta en el promedio)`;
}

function fmt(valor: null | number | undefined) {
  return valor === null || valor === undefined ? '—' : valor.toFixed(2);
}

function claseFila(fila: FilaVista) {
  return recientes.value.has(fila.idInscripcion) ? 'semfa-fila-nueva' : '';
}

// ------------------------------------------------------------------ jurados

/** Avance de cada jurado: en la categoría elegida, o en toda la actividad. */
const avanceJurados = computed(() => {
  const ultima = new Map((datos.value?.jurados ?? []).map((j) => [j.idJurado, j.ultimaEvaluacion]));
  let lista: { detalle: string; esperadas: number; hechas: number; idJurado: number; nombre: string; ultima: null | string }[];
  const cat = categoria.value;
  if (vista.value === 'categoria' && cat) {
    lista = cat.jurados.map((j) => {
      const hechas = cat.filas.reduce((suma, f) => {
        const nota = f.notas.find((n) => n.idJurado === j.idJurado);
        return suma + Math.min(nota?.rubricas ?? 0, cat.rubricas);
      }, 0);
      return {
        detalle: j.asignado ? `${cat.rubricas} rúbricas × ${cat.proyectos} proyectos` : 'Ya no está asignado',
        esperadas: j.asignado ? cat.proyectos * cat.rubricas : hechas,
        hechas,
        idJurado: j.idJurado,
        nombre: j.nombre,
        ultima: ultima.get(j.idJurado) ?? null,
      };
    });
  } else {
    lista = (datos.value?.jurados ?? []).map((j) => ({
      detalle: j.categorias.join(' · '),
      esperadas: j.evaluacionesEsperadas,
      hechas: j.evaluacionesHechas,
      idJurado: j.idJurado,
      nombre: j.nombre,
      ultima: j.ultimaEvaluacion,
    }));
  }
  return lista.sort(
    (a, b) => b.esperadas - b.hechas - (a.esperadas - a.hechas) || a.nombre.localeCompare(b.nombre, 'es'),
  );
});

const juradosAlDia = computed(
  () => (datos.value?.jurados ?? []).filter((j) => j.evaluacionesHechas >= j.evaluacionesEsperadas).length,
);

// ------------------------------------------------------------------ reportes

function archivo(...partes: (null | string | undefined)[]) {
  const base = partes
    .filter(Boolean)
    .map((p) => normalizarTexto(p).replaceAll(/[^a-z0-9]+/g, '-'))
    .join('-')
    .replaceAll(/^-+|-+$/g, '');
  return `${base.slice(0, 90) || 'reporte'}.pdf`;
}

/** Abre el PDF en otra pestaña (los mismos de «Resultados y reportes»). */
async function descargar(clave: string, pdf: PdfResultados, nombre: string) {
  if (idActividad.value === undefined || descargando.value) return;
  descargando.value = clave;
  try {
    await obtenerPdfResultados(idActividad.value, pdf, { abrir: true, membrete: true, nombre });
  } catch {
    // El interceptor ya avisó.
  } finally {
    descargando.value = undefined;
  }
}

const router = useRouter();

function alElegirReporte({ key }: { key: number | string }) {
  const actividad = datos.value?.actividad.nombre;
  if (key === 'acta') {
    descargar('acta', PDF_RESULTADOS.ranking(), archivo('acta-resultados', actividad));
  } else if (key === 'categoria' && categoria.value) {
    descargar(
      'categoria',
      PDF_RESULTADOS.consolidado(categoria.value.idCategoria),
      archivo('cuadro-consolidado', categoria.value.nombre),
    );
  } else if (key === 'reportes') {
    router.push({ name: 'SemfaReportes' });
  }
}
</script>

<template>
  <Page description="Avance de la evaluación de los jurados, en vivo" title="Panel de evaluación">
    <!-- Cabecera: actividad, estado en vivo y reportes -->
    <Card :body-style="{ padding: '12px 16px' }" class="mb-3 overflow-hidden rounded-xl">
      <div class="flex flex-wrap items-center justify-between gap-3">
        <div class="flex min-w-0 flex-wrap items-center gap-3">
          <span class="flex size-10 shrink-0 items-center justify-center rounded-xl bg-primary/10 text-primary">
            <IconifyIcon class="size-5" icon="lucide:gauge" />
          </span>
          <div class="min-w-0">
            <div class="text-xs text-muted-foreground">Actividad (cámbiela en la barra superior)</div>
            <div class="max-w-md truncate text-base font-semibold">{{ nombreActividad || 'Sin actividad elegida' }}</div>
          </div>
          <SemfaEstadoEvaluacion v-if="actividadTrabajo" :actividad="actividadTrabajo" />
          <Tooltip
            :title="
              conectado
                ? 'Se actualiza solo cuando un jurado guarda una evaluación'
                : 'Sin conexión en vivo: reintentando. Use «Actualizar».'
            "
          >
            <span
              :class="conectado ? 'bg-emerald-500/10 text-emerald-700' : 'bg-muted text-muted-foreground'"
              class="flex items-center gap-1.5 rounded-full px-2.5 py-1 text-xs font-medium"
            >
              <span :class="conectado ? 'semfa-pulso bg-emerald-500' : 'bg-slate-400'" class="size-2 rounded-full"></span>
              {{ conectado ? 'En vivo' : 'Sin conexión' }}
            </span>
          </Tooltip>
          <span v-if="actualizado" class="text-xs text-muted-foreground">
            Actualizado {{ actualizado.toLocaleTimeString('es', { hour: '2-digit', minute: '2-digit', second: '2-digit' }) }}
          </span>
        </div>

        <div class="flex items-center gap-2">
          <Button
            :disabled="idActividad === undefined"
            :loading="cargando"
            class="semfa-btn semfa-btn--neutro"
            @click="cargar()"
          >
            <IconifyIcon v-if="!cargando" class="size-4" icon="lucide:refresh-cw" />
            Actualizar
          </Button>
          <Dropdown :disabled="!datos" :trigger="['click']">
            <Button :loading="descargando === 'acta' || descargando === 'categoria'" class="semfa-btn semfa-btn--primario">
              <IconifyIcon class="size-4" icon="lucide:file-down" />
              Reportes PDF
              <IconifyIcon class="size-3.5" icon="lucide:chevron-down" />
            </Button>
            <template #overlay>
              <Menu @click="alElegirReporte">
                <Menu.Item key="acta" :disabled="!rankingCompleto">
                  <span class="flex items-center gap-2">
                    <IconifyIcon class="size-4" icon="lucide:trophy" />
                    {{ rankingCompleto ? 'Acta de resultados (todas las categorías)' : 'Acta disponible al finalizar todas las categorías' }}
                  </span>
                </Menu.Item>
                <Menu.Item key="categoria" :disabled="vista !== 'categoria' || !categoria">
                  <span class="flex items-center gap-2">
                    <IconifyIcon class="size-4" icon="lucide:table-2" />
                    {{ categoria && vista === 'categoria' ? `Consolidado: ${categoria.nombre}` : 'Consolidado (elija una categoría)' }}
                  </span>
                </Menu.Item>
                <Menu.Divider />
                <Menu.Item key="reportes">
                  <span class="flex items-center gap-2">
                    <IconifyIcon class="size-4" icon="lucide:file-chart-column" />
                    Más reportes y pantalla TV…
                  </span>
                </Menu.Item>
              </Menu>
            </template>
          </Dropdown>
        </div>
      </div>

      <!-- Indicadores -->
      <div v-if="resumen" class="mt-3 grid grid-cols-2 gap-3 border-t border-border pt-3 lg:grid-cols-4">
        <div>
          <div class="flex items-baseline justify-between text-xs text-muted-foreground">
            Proyectos con evaluación completa
            <span class="tabular-nums">{{ porcentaje(resumen.completos, resumen.proyectos) }} %</span>
          </div>
          <div class="text-xl font-semibold tabular-nums">
            {{ resumen.completos }}<span class="text-sm font-normal text-muted-foreground"> / {{ resumen.proyectos }}</span>
          </div>
          <div class="semfa-barra mt-1"><span :style="{ width: `${porcentaje(resumen.completos, resumen.proyectos)}%` }" class="bg-emerald-500"></span></div>
        </div>
        <div>
          <div class="flex items-baseline justify-between text-xs text-muted-foreground">
            Evaluaciones registradas
            <span class="tabular-nums">{{ porcentaje(resumen.evaluacionesHechas, resumen.evaluacionesEsperadas) }} %</span>
          </div>
          <div class="text-xl font-semibold tabular-nums">
            {{ resumen.evaluacionesHechas }}<span class="text-sm font-normal text-muted-foreground"> / {{ resumen.evaluacionesEsperadas }}</span>
          </div>
          <div class="semfa-barra mt-1">
            <span :style="{ width: `${porcentaje(resumen.evaluacionesHechas, resumen.evaluacionesEsperadas)}%` }" class="bg-primary"></span>
          </div>
        </div>
        <div>
          <div class="text-xs text-muted-foreground">Pendientes</div>
          <div class="flex flex-wrap items-baseline gap-x-3 text-sm">
            <span><strong class="text-xl tabular-nums text-amber-600">{{ resumen.enProceso }}</strong> en proceso</span>
            <span><strong class="text-xl tabular-nums text-slate-500">{{ resumen.sinIniciar }}</strong> sin iniciar</span>
            <span v-if="resumen.sinJurados > 0">
              <strong class="text-xl tabular-nums text-red-600">{{ resumen.sinJurados }}</strong> sin jurados
            </span>
          </div>
        </div>
        <div>
          <div class="text-xs text-muted-foreground">Jurados al día</div>
          <div class="text-xl font-semibold tabular-nums">
            {{ juradosAlDia }}<span class="text-sm font-normal text-muted-foreground"> / {{ datos?.jurados.length ?? 0 }}</span>
          </div>
          <div class="text-xs text-muted-foreground">
            {{ (datos?.jurados.length ?? 0) - juradosAlDia }} con evaluaciones pendientes
          </div>
        </div>
      </div>
    </Card>

    <!-- Estados vacíos -->
    <div
      v-if="actividadesCargadas && trabajo.actividades.length === 0"
      class="flex flex-col items-center gap-2 py-16 text-center text-muted-foreground"
    >
      <IconifyIcon class="size-10 opacity-60" icon="lucide:calendar-x" />
      No hay actividades registradas.
      <span class="text-xs">Créelas en Administración › Actividad.</span>
    </div>
    <div v-else-if="!datos && cargando" class="flex flex-col items-center gap-2 py-16 text-muted-foreground">
      <IconifyIcon class="size-8 animate-spin opacity-60" icon="lucide:loader-circle" />
      Calculando el avance…
    </div>
    <div
      v-else-if="datos && categorias.length === 0"
      class="flex flex-col items-center gap-2 py-16 text-center text-muted-foreground"
    >
      <IconifyIcon class="size-10 opacity-60" icon="lucide:tags" />
      Esta actividad no tiene categorías todavía.
    </div>

    <div v-else-if="datos" class="grid grid-cols-1 gap-3 xl:grid-cols-[minmax(0,1fr)_300px]">
      <!-- Resultados -->
      <Card :body-style="{ padding: 0 }" class="min-w-0 overflow-hidden rounded-xl">
        <div class="flex flex-col gap-2.5 border-b border-border px-4 py-3">
          <div class="flex flex-wrap items-center justify-between gap-2">
            <Segmented
              v-model:value="vista"
              :options="[
                { label: 'Por categoría', value: 'categoria' },
                { label: 'General', value: 'general' },
              ]"
            />
            <div class="flex flex-wrap items-center gap-2">
              <Select
                v-model:value="filtroEstado"
                :options="[
                  { label: `Todos los estados (${filasVista.length})`, value: '' },
                  ...(Object.keys(ESTADOS) as EstadoEvaluacion[])
                    .filter((e) => conteoEstados[e] > 0)
                    .map((e) => ({ label: `${ESTADOS[e].texto} (${conteoEstados[e]})`, value: e })),
                ]"
                class="w-48"
              />
              <Input v-model:value="busqueda" allow-clear class="w-56" placeholder="Buscar proyecto…">
                <template #prefix>
                  <IconifyIcon class="size-4 text-muted-foreground" icon="lucide:search" />
                </template>
              </Input>
            </div>
          </div>

          <!-- Categorías (vista por categoría) -->
          <div v-if="vista === 'categoria'" class="flex flex-wrap gap-1.5">
            <button
              v-for="c in categorias"
              :key="c.idCategoria"
              :class="{ 'is-activo': c.idCategoria === idCategoria }"
              class="semfa-chip text-xs"
              type="button"
              @click="idCategoria = c.idCategoria"
            >
              <span
                :class="
                  c.proyectos === 0
                    ? 'bg-slate-300'
                    : c.completos === c.proyectos
                      ? 'bg-emerald-500'
                      : 'bg-amber-500'
                "
                class="size-2 shrink-0 rounded-full"
              ></span>
              {{ c.nombre }}
              <span class="tabular-nums opacity-70">{{ c.completos }}/{{ c.proyectos }}</span>
            </button>
          </div>

          <!-- Categorías de participante (vista general) -->
          <div v-else-if="opcionesCatParticipante.length > 1" class="flex flex-wrap gap-1.5">
            <button
              :class="{ 'is-activo': !filtroCatParticipante }"
              class="semfa-chip text-xs"
              type="button"
              @click="filtroCatParticipante = undefined"
            >
              Todas
            </button>
            <button
              v-for="c in opcionesCatParticipante"
              :key="c.nombre"
              :class="{ 'is-activo': filtroCatParticipante === c.nombre }"
              class="semfa-chip text-xs"
              type="button"
              @click="filtroCatParticipante = c.nombre"
            >
              {{ c.nombre }} <span class="tabular-nums opacity-70">{{ c.total }}</span>
            </button>
          </div>
          <p v-else class="m-0 text-xs text-muted-foreground">
            Todos los proyectos de la actividad ordenados por promedio (sobre 100).
          </p>

          <div
            v-if="vista === 'categoria' && categoria"
            class="flex flex-wrap items-center gap-x-4 gap-y-1 text-xs text-muted-foreground"
          >
            <span>{{ categoria.rubricas }} rúbrica(s) por proyecto</span>
            <span>{{ categoria.jurados.filter((j) => j.asignado).length }} jurado(s) asignado(s)</span>
            <span>
              Evaluaciones {{ categoria.evaluacionesHechas }}/{{ categoria.evaluacionesEsperadas }}
              ({{ porcentaje(categoria.evaluacionesHechas, categoria.evaluacionesEsperadas) }} %)
            </span>
            <span class="ml-auto">El promedio solo cuenta a los jurados que llenaron todas las rúbricas.</span>
          </div>
        </div>

        <Table
          :columns="columnas"
          :data-source="filtrados"
          :loading="cargando"
          :pagination="paginacion"
          :row-class-name="claseFila"
          :scroll="{ x: anchoTabla }"
          class="semfa-tabla"
          row-key="idInscripcion"
          size="small"
          @change="alCambiarTabla"
        >
          <template #headerCell="{ column }">
            <template v-if="String(column.key).startsWith('j-')">
              <Tooltip :title="column.title">
                <span class="flex items-center justify-center gap-1">
                  <SemfaAvatar :texto="inicialesDeNombre(String(column.title))" />
                  <span class="truncate">{{ nombreCorto(String(column.title)) }}</span>
                </span>
              </Tooltip>
            </template>
          </template>

          <template #bodyCell="{ column, record }">
            <template v-if="column.key === 'proyecto'">
              <Tooltip :title="record.proyectoTexto" placement="topLeft">
                <span>{{ record.proyectoTexto }}</span>
              </Tooltip>
            </template>

            <template v-else-if="column.key === 'categoria'">
              <span class="text-muted-foreground">{{ record.categoriaNombre }}</span>
            </template>

            <template v-else-if="String(column.key).startsWith('j-')">
              <span v-if="!notaCelda(record, column.key)" class="text-muted-foreground">—</span>
              <Tooltip v-else :title="textoNota(record as FilaVista, notaCelda(record, column.key)!)">
                <span
                  :class="notaCelda(record, column.key)!.completa ? 'font-medium' : 'text-amber-600'"
                  class="tabular-nums"
                >
                  {{ notaCelda(record, column.key)!.total.toFixed(2) }}
                  <small v-if="!notaCelda(record, column.key)!.completa" class="opacity-80">
                    {{ notaCelda(record, column.key)!.rubricas }}/{{ record.rubricas }}
                  </small>
                </span>
              </Tooltip>
            </template>

            <template v-else-if="column.key === 'promedio'">
              <span
                :class="record.promedio === null ? 'text-muted-foreground' : 'font-semibold text-primary'"
                class="tabular-nums"
              >
                {{ fmt(record.promedio) }}
              </span>
            </template>

            <template v-else-if="column.key === 'estado'">
              <Tooltip
                :title="`${record.juradosCompletos} de ${record.juradosAsignados} jurado(s) completaron · ${record.evaluacionesHechas}/${record.evaluacionesEsperadas} evaluaciones`"
              >
                <span :class="ESTADOS[record.estado as EstadoEvaluacion].clase" class="semfa-estado">
                  <IconifyIcon class="size-3.5" :icon="ESTADOS[record.estado as EstadoEvaluacion].icono" />
                  {{ ESTADOS[record.estado as EstadoEvaluacion].texto }}
                  <span v-if="record.estado === 'EN_PROCESO'" class="tabular-nums opacity-80">
                    {{ record.evaluacionesHechas }}/{{ record.evaluacionesEsperadas }}
                  </span>
                </span>
              </Tooltip>
            </template>

            <template v-else-if="column.key === 'acciones'">
              <div class="flex justify-center gap-1.5">
                <Tooltip title="Informe del proyecto: rúbricas y criterios por jurado (PDF)">
                  <Button
                    :disabled="record.evaluacionesHechas === 0"
                    :loading="descargando === `p-${record.idInscripcion}`"
                    class="semfa-btn semfa-btn--suave-primario"
                    size="small"
                    @click="
                      descargar(
                        `p-${record.idInscripcion}`,
                        PDF_RESULTADOS.participante(record.idInscripcion),
                        archivo('informe', record.proyectoTexto),
                      )
                    "
                  >
                    <IconifyIcon v-if="descargando !== `p-${record.idInscripcion}`" class="size-3.5" icon="lucide:file-text" />
                  </Button>
                </Tooltip>
              </div>
            </template>
          </template>

          <template #emptyText>
            <div class="flex flex-col items-center gap-2 py-8 text-muted-foreground">
              <IconifyIcon class="size-10 opacity-60" icon="lucide:search-x" />
              <span v-if="busqueda.trim() || filtroEstado">No hay proyectos con ese filtro</span>
              <span v-else>Sin proyectos inscritos</span>
            </div>
          </template>
        </Table>
      </Card>

      <!-- Avance de jurados -->
      <Card :body-style="{ padding: 0 }" class="overflow-hidden rounded-xl">
        <div class="border-b border-border px-4 py-3">
          <div class="flex items-center gap-2 font-medium">
            <IconifyIcon class="size-4 text-primary" icon="lucide:users" />
            Avance de jurados
          </div>
          <div class="truncate text-xs text-muted-foreground">
            {{ vista === 'categoria' && categoria ? categoria.nombre : 'Toda la actividad' }} · pendientes primero
          </div>
        </div>
        <div class="flex max-h-[560px] flex-col overflow-y-auto">
          <div
            v-for="j in avanceJurados"
            :key="j.idJurado"
            class="flex flex-col gap-1 border-b border-border px-4 py-2 last:border-b-0"
          >
            <div class="flex items-center gap-2">
              <SemfaAvatar :texto="inicialesDeNombre(j.nombre)" />
              <div class="min-w-0 flex-1">
                <div class="truncate text-sm font-medium">{{ j.nombre }}</div>
                <Tooltip :title="j.detalle" placement="left">
                  <div class="truncate text-xs text-muted-foreground">{{ j.detalle || '—' }}</div>
                </Tooltip>
              </div>
              <span
                :class="j.hechas >= j.esperadas ? 'text-emerald-600' : 'text-amber-600'"
                class="text-sm font-semibold tabular-nums"
              >
                {{ j.hechas }}/{{ j.esperadas }}
              </span>
            </div>
            <div class="semfa-barra mt-1">
              <span
                :class="j.hechas >= j.esperadas ? 'bg-emerald-500' : 'bg-amber-500'"
                :style="{ width: `${porcentaje(j.hechas, j.esperadas)}%` }"
              ></span>
            </div>
            <div class="flex items-center gap-1 text-[11px] text-muted-foreground">
              <IconifyIcon class="size-3" icon="lucide:clock" />
              {{ tiempoTranscurrido(j.ultima) || 'Sin evaluaciones' }}
            </div>
          </div>
          <div v-if="avanceJurados.length === 0" class="px-4 py-8 text-center text-sm text-muted-foreground">
            Sin jurados asignados.
          </div>
        </div>
      </Card>
    </div>
  </Page>
</template>

<style scoped>
.semfa-pulso {
  animation: semfa-pulso 1.6s ease-in-out infinite;
}

@keyframes semfa-pulso {
  0%,
  100% {
    box-shadow: 0 0 0 0 rgb(16 185 129 / 55%);
  }

  50% {
    box-shadow: 0 0 0 5px rgb(16 185 129 / 0%);
  }
}

:deep(.semfa-fila-nueva > td) {
  animation: semfa-fila-nueva 6s ease-out;
}

@keyframes semfa-fila-nueva {
  0%,
  40% {
    background: rgb(16 185 129 / 16%);
  }

  100% {
    background: transparent;
  }
}
</style>
