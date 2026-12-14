<script lang="ts" setup>
import type { TableColumnsType } from 'ant-design-vue';

import type { Producto, Unidad } from '#/api/restaurante/catalogo';
import type { ComponenteSolicitud, Receta } from '#/api/restaurante/recetas';

import { computed, onMounted, ref } from 'vue';

import {
  Alert,
  Button,
  Card,
  Input,
  InputNumber,
  message,
  Modal,
  Select,
  SelectOption,
  Space,
  Table,
  Tag,
} from 'ant-design-vue';

import * as catalogo from '#/api/restaurante/catalogo';
import * as recetasApi from '#/api/restaurante/recetas';
import { useSesionStore } from '#/store/sesion';
import { type LineaReceta, validarComponentes } from '#/utils/recetas';
import { intentar, requerir } from '#/utils/restaurante';

defineOptions({ name: 'Recetas' });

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
const insumos = ref<Producto[]>([]);
const unidades = ref<Unidad[]>([]);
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
  if (idSucursal.value === null) return;
  cargando.value = true;
  const [productos, uns] = await Promise.all([
    intentar(() => todosLosProductos()),
    intentar(() => catalogo.listarUnidades(requerir(idSucursal.value))),
  ]);
  unidades.value = uns ?? [];
  const todos = productos ?? [];
  insumos.value = todos.filter(
    (p) => p.tipo === 'INSUMO' && p.idUnidadBase !== null && p.activo && !p.archivado,
  );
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

const modal = ref(false);
const filaEditada = ref<FilaPlato | null>(null);
const lineas = ref<LineaReceta[]>([]);
const instrucciones = ref('');
const guardando = ref(false);

const puedeGuardarEnFila = computed(() =>
  filaEditada.value?.receta
    ? sesion.tiene('recetas.editar')
    : sesion.tiene('recetas.crear'),
);

function nombreUnidad(idProducto: number | undefined) {
  const insumo = insumos.value.find((i) => i.idProducto === idProducto);
  const unidad = unidades.value.find(
    (u) => u.idUnidadMedida === insumo?.idUnidadBase,
  );
  return unidad?.nombre ?? '';
}

function abrirEditor(fila: FilaPlato) {
  filaEditada.value = fila;
  lineas.value = (fila.receta?.componentes ?? []).map((c) => ({
    cantidad: c.cantidad,
    idProductoInsumo: c.idProductoInsumo,
  }));
  if (lineas.value.length === 0) agregarLinea();
  instrucciones.value = fila.receta?.instrucciones ?? '';
  modal.value = true;
}

function agregarLinea() {
  lineas.value.push({ cantidad: undefined, idProductoInsumo: undefined });
}

function quitarLinea(indice: number) {
  lineas.value.splice(indice, 1);
}

async function guardar() {
  const fila = filaEditada.value;
  if (!fila || idSucursal.value === null) return;
  const error = validarComponentes(lineas.value);
  if (error) {
    message.warning(error);
    return;
  }
  const componentes: ComponenteSolicitud[] = lineas.value.map((l) => ({
    cantidad: Number(l.cantidad),
    idProductoInsumo: requerir(l.idProductoInsumo),
  }));
  guardando.value = true;
  const res = await intentar(() =>
    recetasApi.crearVersionReceta(requerir(idSucursal.value), fila.idProducto, {
      componentes,
      idVarianteProducto: fila.idVariante,
      instrucciones: instrucciones.value.trim() || null,
    }),
  );
  guardando.value = false;
  if (res) {
    message.success(`Receta guardada como versión ${res.numeroVersion}`);
    modal.value = false;
    await cargarRecetaDe(fila);
  }
}

onMounted(() => {
  void cargarTodo();
});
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
              @click="abrirEditor(record as FilaPlato)"
              >
{{ record.receta ? 'Nueva versión' : 'Crear receta' }}
</Button>
          </template>
        </template>
      </Table>
    </Card>

    <Modal
      v-model:open="modal"
      :title="`Receta: ${filaEditada?.nombre ?? ''}`"
      :confirm-loading="guardando"
      :ok-button-props="{ disabled: !puedeGuardarEnFila }"
      ok-text="Guardar como nueva versión"
      cancel-text="Cancelar"
      width="720px"
      @ok="guardar"
    >
      <Alert
        v-if="!puedeGuardarEnFila"
        type="info"
        show-icon
        class="mb-3"
        message="No tiene permiso para guardar recetas de este plato."
      />
      <Alert
        v-if="filaEditada?.receta"
        type="info"
        show-icon
        class="mb-3"
        :message="`Versión actual: ${filaEditada.receta.numeroVersion}. Al guardar se crea la versión ${filaEditada.receta.numeroVersion + 1}; la anterior queda en el historial.`"
      />
      <Alert
        v-else
        type="warning"
        show-icon
        class="mb-3"
        message="Este plato no tiene receta. Al guardarla, la venta descontará sus insumos."
      />

      <Space direction="vertical" :size="8" style="width: 100%">
        <div
          v-for="(linea, indice) in lineas"
          :key="indice"
          style="display: flex; gap: 8px; align-items: center"
        >
          <Select
            v-model:value="linea.idProductoInsumo"
            show-search
            option-filter-prop="label"
            placeholder="Insumo"
            style="flex: 1"
          >
            <SelectOption
              v-for="i in insumos"
              :key="i.idProducto"
              :value="i.idProducto"
              :label="i.nombre"
              >
{{ i.nombre }}
</SelectOption>
          </Select>
          <InputNumber
            v-model:value="linea.cantidad"
            :min="0.000001"
            :precision="6"
            placeholder="Cantidad"
            style="width: 140px"
          />
          <span style="width: 80px">{{
            nombreUnidad(linea.idProductoInsumo)
          }}</span>
          <Button danger size="small" @click="quitarLinea(indice)">Quitar</Button>
        </div>
        <Button type="dashed" block @click="agregarLinea">+ Agregar insumo</Button>
      </Space>

      <label class="mt-3 block">Preparación (opcional)
        <Input.TextArea v-model:value="instrucciones" :maxlength="2000" :rows="3" />
      </label>
      <p class="mt-2 text-gray-500">
        Cantidades por una porción del plato. Hasta 6 decimales.
      </p>
    </Modal>
  </Space>
</template>
