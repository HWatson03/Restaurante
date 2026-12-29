<script lang="ts" setup>
import type { TableColumnsType } from 'ant-design-vue';

import type { Producto } from '#/api/restaurante/catalogo';
import type { Receta } from '#/api/restaurante/recetas';

import { computed, ref, watch } from 'vue';

import { Alert, Button, Card, Space, Table, Tag } from 'ant-design-vue';

import * as catalogo from '#/api/restaurante/catalogo';
import * as recetasApi from '#/api/restaurante/recetas';
import { useSesionStore } from '#/store/sesion';
import { usePestanaActiva } from '#/utils/pestana-activa';
import { intentar, requerir } from '#/utils/restaurante';

import EditorReceta from '../EditorReceta.vue';

defineOptions({ name: 'Recetas' });

const pestanaActiva = usePestanaActiva();

const sesion = useSesionStore();
const idSucursal = computed(() => sesion.idSucursal);
const puedeEditar = computed(() => sesion.tieneAlguno(['recetas.crear', 'recetas.editar']));

/** Una fila por plato, o por variante si el plato tiene variantes. */
interface FilaPlato {
  idProducto: number;
  idVariante: null | number;
  nombre: string;
  receta: null | Receta;
  cargando: boolean;
}

const filas = ref<FilaPlato[]>([]);
const cargando = ref(false);
const sinReceta = computed(() => filas.value.filter((f) => !f.receta).length);

/** Lee todas las páginas de productos (el servidor limita el tamaño de página a 100). */
async function todosLosProductos(): Promise<Producto[]> {
  const todos: Producto[] = [];
  let pagina = 0;
  for (;;) {
    const res = await catalogo.listarProductos({
      idSucursal: requerir(idSucursal.value),
      pagina,
      tamano: 100,
    });
    if (!res) break;
    todos.push(...res.contenido);
    if (res.ultima) break;
    pagina += 1;
  }
  return todos;
}

async function cargarRecetaDe(fila: FilaPlato) {
  fila.cargando = true;
  const historial = await intentar(() =>
    recetasApi.listarRecetas(
      requerir(idSucursal.value),
      fila.idProducto,
      fila.idVariante ?? undefined,
    ),
  );
  fila.receta = historial?.[0] ?? null;
  fila.cargando = false;
}

async function cargarTodo() {
  if (idSucursal.value === null || cargando.value) return;
  cargando.value = true;
  const todos = (await intentar(() => todosLosProductos())) ?? [];
  const platos = todos.filter((p) => p.tipo === 'PLATO' && p.activo && !p.archivado);
  filas.value = platos.flatMap((p): FilaPlato[] =>
    p.variantes.length > 0
      ? p.variantes
          .filter((v) => v.activa)
          .map((v) => ({
            cargando: false,
            idProducto: p.idProducto,
            idVariante: v.idVarianteProducto,
            nombre: `${p.nombre} — ${v.nombre}`,
            receta: null,
          }))
      : [
          {
            cargando: false,
            idProducto: p.idProducto,
            idVariante: null,
            nombre: p.nombre,
            receta: null,
          },
        ],
  );
  await Promise.all(filas.value.map((f) => cargarRecetaDe(f)));
  cargando.value = false;
}

const columnas: TableColumnsType<FilaPlato> = [
  { dataIndex: 'nombre', key: 'nombre', title: 'Plato' },
  { key: 'estado', title: 'Receta', width: 180 },
  { key: 'insumos', title: 'Insumos', width: 100 },
  { key: 'acciones', title: '', width: 150 },
];

/* ---------- Editor ---------- */

const filaEditada = ref<FilaPlato | null>(null);

function actualizarFila(receta: Receta) {
  if (filaEditada.value) filaEditada.value.receta = receta;
  filaEditada.value = null;
}

watch(pestanaActiva, (activa) => {
  if (activa && !filaEditada.value) void cargarTodo();
}, { immediate: true });
</script>

<template>
  <Space direction="vertical" :size="16" style="width: 100%">
    <Alert
      v-if="!cargando && sinReceta > 0"
      type="warning"
      show-icon
      :message="`${sinReceta} plato(s) sin receta`"
      description="Un plato sin receta se vende pero no descuenta insumos del inventario."
    />

    <Card title="Recetas por plato">
      <template #extra>
        <Tag>{{ filas.length }} platos</Tag>
      </template>
      <Table
        :columns="columnas"
        :data-source="filas"
        :loading="cargando"
        :pagination="{ pageSize: 15, showSizeChanger: false }"
        :row-key="(f: FilaPlato) => `${f.idProducto}-${f.idVariante ?? 0}`"
        size="middle"
      >
        <template #bodyCell="{ column, record }">
          <template v-if="column.key === 'estado'">
            <Tag v-if="record.receta" color="green">
Versión {{ record.receta.numeroVersion }}
</Tag>
            <Tag v-else color="red">Sin receta</Tag>
          </template>
          <template v-else-if="column.key === 'insumos'">
            {{ record.receta?.componentes.length ?? 0 }}
          </template>
          <template v-else-if="column.key === 'acciones'">
            <Button
              v-if="puedeEditar"
              size="small"
              @click="filaEditada = record as FilaPlato"
              >
{{ record.receta ? 'Nueva versión' : 'Crear receta' }}
</Button>
          </template>
        </template>
      </Table>
    </Card>

    <EditorReceta
      v-if="filaEditada && idSucursal !== null"
      :open="pestanaActiva"
      :id-producto="filaEditada.idProducto"
      :id-sucursal="idSucursal"
      :nombre="filaEditada.nombre"
      :objetivos="[{ idVariante: filaEditada.idVariante, nombre: filaEditada.nombre }]"
      @cerrar="filaEditada = null"
      @guardada="actualizarFila"
    />
  </Space>
</template>
