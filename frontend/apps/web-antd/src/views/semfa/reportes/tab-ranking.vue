<script lang="ts" setup>
import type { ColumnsType } from 'ant-design-vue/es/table';

import type { ResultadosCategoria, ResultadosProyecto } from '#/api/resultados';

import { computed } from 'vue';

import { IconifyIcon } from '@vben/icons';

import { Input, Table, Tooltip } from 'ant-design-vue';

import { PDF_RESULTADOS } from '#/api/resultados';
import { useTablaLocal } from '#/composables/useTablaLocal';

import BotonPdf from './boton-pdf.vue';
import { archivo, ESTADOS, fmt } from './compartido';

defineOptions({ name: 'SemfaReporteRanking' });

/** Ranking de una categoría: solo el puntaje final (lo mismo que el acta y la TV). */
const props = defineProps<{ actividad: string; categoria: ResultadosCategoria }>();

const proyectos = computed(() => props.categoria.proyectos);
const { alCambiarTabla, busqueda, filtrados, paginacion } = useTablaLocal(proyectos, {
  camposBusqueda: ['nombre', 'institucion'],
});

const sinPuesto = computed(() => props.categoria.proyectos.filter((p) => p.puesto === 0).length);
const disponible = computed(() => props.categoria.proyectos.length > 0
  && props.categoria.completos === props.categoria.proyectos.length);

const columnas: ColumnsType<ResultadosProyecto> = [
  { align: 'center', key: 'puesto', title: 'Puesto', width: 76 },
  { dataIndex: 'nombre', ellipsis: true, key: 'nombre', title: 'Proyecto / participante' },
  { dataIndex: 'institucion', ellipsis: true, key: 'institucion', title: 'Institución', width: 260 },
  { align: 'right', key: 'puntaje', title: 'Puntaje final', width: 150 },
  { key: 'estado', title: 'Evaluación', width: 150 },
];

const MEDALLAS: Record<number, string> = {
  1: 'bg-amber-400 text-white',
  2: 'bg-slate-400 text-white',
  3: 'bg-orange-700/80 text-white',
};

function porcentaje(p: ResultadosProyecto) {
  const max = props.categoria.puntajeMaximo;
  return p.puntaje === null || max <= 0 ? 0 : Math.min(100, (p.puntaje * 100) / max);
}
</script>

<template>
  <div>
    <div v-if="!disponible" class="p-8 text-center text-sm text-muted-foreground">
      El ranking de esta categoría se habilitará cuando todos los participantes terminen de ser evaluados.
      <span v-if="sinPuesto > 0"> Faltan {{ sinPuesto }}.</span>
    </div>
    <template v-else>
    <div class="flex flex-wrap items-center justify-between gap-2 px-4 py-3">
      <div class="text-xs text-muted-foreground">
        Puntaje final = promedio de los totales de los jurados (máx. {{ categoria.puntajeMaximo }} pts).
        Solo los proyectos con todas sus evaluaciones tienen puesto.
        <span v-if="sinPuesto > 0" class="text-amber-600">{{ sinPuesto }} aún en evaluación.</span>
      </div>
      <div class="flex flex-wrap items-center gap-2">
        <Input v-model:value="busqueda" allow-clear placeholder="Buscar proyecto…" size="small" style="width: 220px">
          <template #prefix><IconifyIcon class="size-4 text-muted-foreground" icon="lucide:search" /></template>
        </Input>
        <BotonPdf
          :clave="`ranking-${categoria.idCategoria}`"
          :nombre="archivo('acta-resultados', categoria.nombre)"
          :pdf="PDF_RESULTADOS.ranking(categoria.idCategoria)"
          etiqueta="Acta de la categoría"
          tooltip="Puesto y puntaje final, con firmas de los jurados (publicable)"
        />
        <BotonPdf
          :nombre="archivo('acta-resultados', actividad)"
          :pdf="PDF_RESULTADOS.ranking()"
          clave="ranking-todas"
          etiqueta="Todas las categorías"
          tooltip="Un acta por categoría en un solo PDF"
        />
      </div>
    </div>

    <Table
      :columns="columnas"
      :data-source="filtrados"
      :pagination="paginacion"
      class="semfa-tabla"
      row-key="idInscripcion"
      size="small"
      @change="alCambiarTabla"
    >
      <template #bodyCell="{ column, record }">
        <template v-if="column.key === 'puesto'">
          <span
            v-if="record.puesto > 0"
            :class="MEDALLAS[record.puesto] ?? 'bg-muted text-muted-foreground'"
            class="inline-flex size-6 items-center justify-center rounded-full text-xs font-bold tabular-nums"
          >
            {{ record.puesto }}
          </span>
          <span v-else class="text-muted-foreground">—</span>
        </template>
        <template v-else-if="column.key === 'nombre'">
          <Tooltip :title="record.nombre" placement="topLeft">
            <span :class="{ 'font-semibold': record.puesto > 0 && record.puesto <= 3 }">{{ record.nombre || '—' }}</span>
          </Tooltip>
        </template>
        <template v-else-if="column.key === 'institucion'">
          <Tooltip :title="record.institucion" placement="topLeft">
            <span class="text-muted-foreground">{{ record.institucion || '—' }}</span>
          </Tooltip>
        </template>
        <template v-else-if="column.key === 'puntaje'">
          <div class="flex items-center justify-end gap-2">
            <div class="semfa-barra w-14">
              <span :style="{ width: `${porcentaje(record as ResultadosProyecto)}%` }" class="bg-primary/70"></span>
            </div>
            <span
              :class="record.puesto > 0 ? 'font-semibold text-foreground' : 'text-muted-foreground'"
              class="w-14 text-right tabular-nums"
            >
              {{ fmt(record.puntaje) }}
            </span>
          </div>
        </template>
        <template v-else-if="column.key === 'estado'">
          <Tooltip :title="`${record.juradosCompletos} de ${record.juradosAsignados} jurado(s) con calificación completa`">
            <span :class="ESTADOS[record.estado as keyof typeof ESTADOS].clase" class="semfa-estado">
              {{ ESTADOS[record.estado as keyof typeof ESTADOS].texto }}
              <span v-if="record.estado === 'EN_PROCESO'" class="tabular-nums opacity-80">
                {{ record.juradosCompletos }}/{{ record.juradosAsignados }}
              </span>
            </span>
          </Tooltip>
        </template>
      </template>
      <template #emptyText>
        <div class="flex flex-col items-center gap-2 py-8 text-muted-foreground">
          <IconifyIcon class="size-10 opacity-60" icon="lucide:search-x" />
          {{ busqueda.trim() ? 'No hay proyectos con ese filtro' : 'Sin proyectos inscritos' }}
        </div>
      </template>
    </Table>
    </template>
  </div>
</template>
