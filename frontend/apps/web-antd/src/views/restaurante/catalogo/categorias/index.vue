<script lang="ts" setup>
import type { TableColumnsType } from 'ant-design-vue';

import { computed, onMounted, reactive, ref } from 'vue';

import {
  Button,
  Card,
  Input,
  message,
  Modal,
  Popconfirm,
  Space,
  Table,
  Tag,
} from 'ant-design-vue';

import * as api from '#/api/restaurante/catalogo';
import { useSesionStore } from '#/store/sesion';
import { usePestanaActiva } from '#/utils/pestana-activa';
import { ejecutar, intentar, requerir } from '#/utils/restaurante';

defineOptions({ name: 'CatalogoCategorias' });

const pestanaActiva = usePestanaActiva();

const sesion = useSesionStore();
const puedeEditar = computed(() => sesion.tiene('menu.editar'));

const cargando = ref(false);
const categorias = ref<api.Categoria[]>([]);
const modal = ref(false);
const editando = ref<api.Categoria | null>(null);
const guardando = ref(false);
const form = reactive({ descripcion: '', nombre: '' });

async function cargar() {
  if (sesion.idSucursal === null) return;
  cargando.value = true;
  categorias.value =
    (await intentar(() => api.listarCategorias(requerir(sesion.idSucursal)))) ??
    [];
  cargando.value = false;
}

function abrir(categoria?: api.Categoria) {
  editando.value = categoria ?? null;
  Object.assign(form, {
    descripcion: categoria?.descripcion ?? '',
    nombre: categoria?.nombre ?? '',
  });
  modal.value = true;
}

async function guardar() {
  if (!form.nombre.trim() || sesion.idSucursal === null) {
    message.warning('El nombre es obligatorio.');
    return;
  }
  guardando.value = true;
  const body = {
    descripcion: form.descripcion.trim() || undefined,
    nombre: form.nombre.trim(),
  };
  const ok = editando.value
    ? (await intentar(() =>
        api.editarCategoria(
          requerir(editando.value).idCategoriaMenu,
          requerir(sesion.idSucursal),
          body,
        ),
      )) !== undefined
    : (await intentar(() =>
        api.crearCategoria(requerir(sesion.idSucursal), body),
      )) !== undefined;
  guardando.value = false;
  if (ok) {
    message.success('Categoría guardada');
    modal.value = false;
    await cargar();
  }
}

async function archivar(categoria: api.Categoria) {
  if (sesion.idSucursal === null) return;
  if (
    await ejecutar(() =>
      api.eliminarCategoria(
        categoria.idCategoriaMenu,
        requerir(sesion.idSucursal),
      ),
    )
  ) {
    message.success('Categoría archivada');
    await cargar();
  }
}

const columnas: TableColumnsType<api.Categoria> = [
  { dataIndex: 'nombre', key: 'nombre', title: 'Nombre' },
  { dataIndex: 'descripcion', key: 'descripcion', title: 'Descripción' },
  { key: 'estado', title: 'Estado', width: 120 },
  { key: 'acciones', title: 'Acciones', width: 200 },
];

onMounted(() => {
  void cargar();
});
</script>

<template>
  <Card title="Categorías del menú">
    <template #extra>
      <Button v-if="puedeEditar" type="primary" @click="abrir()">
Nueva categoría
</Button>
    </template>
    <Table
      :columns="columnas"
      :data-source="categorias"
      :loading="cargando"
      :pagination="false"
      row-key="idCategoriaMenu"
      size="middle"
    >
      <template #bodyCell="{ column, record }">
        <template v-if="column.key === 'estado'">
          <Tag :color="record.activa ? 'green' : 'default'">
{{
            record.activa ? 'Activa' : 'Archivada'
          }}
</Tag>
        </template>
        <template v-else-if="column.key === 'acciones' && puedeEditar">
          <Space>
            <Button size="small" @click="abrir(record as api.Categoria)">
Editar
</Button>
            <Popconfirm
              title="¿Archivar esta categoría?"
              ok-text="Archivar"
              cancel-text="Cancelar"
              @confirm="archivar(record as api.Categoria)"
            >
              <Button size="small" danger>Archivar</Button>
            </Popconfirm>
          </Space>
        </template>
      </template>
    </Table>

    <Modal
      :open="pestanaActiva && modal"
      @update:open="modal = $event"
      :title="editando ? 'Editar categoría' : 'Nueva categoría'"
      :confirm-loading="guardando"
      ok-text="Guardar"
      cancel-text="Cancelar"
      @ok="guardar"
    >
      <Space direction="vertical" :size="12" style="width: 100%">
        <label>Nombre *<Input v-model:value="form.nombre" :maxlength="100" /></label>
        <label>Descripción<Input v-model:value="form.descripcion" :maxlength="240" /></label>
      </Space>
    </Modal>
  </Card>
</template>
