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

defineOptions({ name: 'CatalogoProveedores' });

const pestanaActiva = usePestanaActiva();

const sesion = useSesionStore();
const puedeAdministrar = computed(() =>
  sesion.tiene('proveedores.administrar'),
);

const cargando = ref(false);
const proveedores = ref<api.Proveedor[]>([]);
const modal = ref(false);
const editando = ref<api.Proveedor | null>(null);
const guardando = ref(false);
const form = reactive({ contacto: '', nombre: '', notas: '', telefono: '' });

async function cargar() {
  if (sesion.idSucursal === null) return;
  cargando.value = true;
  proveedores.value =
    (await intentar(() =>
      api.listarProveedores(requerir(sesion.idSucursal)),
    )) ?? [];
  cargando.value = false;
}

function abrir(proveedor?: api.Proveedor) {
  editando.value = proveedor ?? null;
  Object.assign(form, {
    contacto: proveedor?.contacto ?? '',
    nombre: proveedor?.nombre ?? '',
    notas: proveedor?.notas ?? '',
    telefono: proveedor?.telefono ?? '',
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
    contacto: form.contacto.trim() || undefined,
    nombre: form.nombre.trim(),
    notas: form.notas.trim() || undefined,
    telefono: form.telefono.trim() || undefined,
  };
  const res = await intentar(() =>
    api.guardarProveedor(
      requerir(sesion.idSucursal),
      body,
      editando.value?.idProveedor,
    ),
  );
  guardando.value = false;
  if (res) {
    message.success('Proveedor guardado');
    modal.value = false;
    await cargar();
  }
}

async function archivar(proveedor: api.Proveedor) {
  if (sesion.idSucursal === null) return;
  if (
    await ejecutar(() =>
      api.eliminarProveedor(proveedor.idProveedor, requerir(sesion.idSucursal)),
    )
  ) {
    message.success('Proveedor archivado');
    await cargar();
  }
}

const columnas: TableColumnsType<api.Proveedor> = [
  { dataIndex: 'nombre', key: 'nombre', title: 'Nombre' },
  { dataIndex: 'contacto', key: 'contacto', title: 'Contacto' },
  { dataIndex: 'telefono', key: 'telefono', title: 'Teléfono' },
  { key: 'estado', title: 'Estado', width: 120 },
  { key: 'acciones', title: 'Acciones', width: 200 },
];

onMounted(() => {
  void cargar();
});
</script>

<template>
  <Card title="Proveedores">
    <template #extra>
      <Button v-if="puedeAdministrar" type="primary" @click="abrir()">
Nuevo proveedor
</Button>
    </template>
    <Table
      :columns="columnas"
      :data-source="proveedores"
      :loading="cargando"
      :pagination="false"
      row-key="idProveedor"
      size="middle"
    >
      <template #bodyCell="{ column, record }">
        <template v-if="column.key === 'estado'">
          <Tag :color="record.activo ? 'green' : 'default'">
{{
            record.activo ? 'Activo' : 'Archivado'
          }}
</Tag>
        </template>
        <template v-else-if="column.key === 'acciones' && puedeAdministrar">
          <Space>
            <Button size="small" @click="abrir(record as api.Proveedor)">
Editar
</Button>
            <Popconfirm
              title="¿Archivar este proveedor?"
              ok-text="Archivar"
              cancel-text="Cancelar"
              @confirm="archivar(record as api.Proveedor)"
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
      :title="editando ? 'Editar proveedor' : 'Nuevo proveedor'"
      :confirm-loading="guardando"
      ok-text="Guardar"
      cancel-text="Cancelar"
      @ok="guardar"
    >
      <Space direction="vertical" :size="12" style="width: 100%">
        <label>Nombre *<Input v-model:value="form.nombre" :maxlength="140" /></label>
        <label>Contacto<Input v-model:value="form.contacto" :maxlength="160" /></label>
        <label>Teléfono<Input v-model:value="form.telefono" :maxlength="40" /></label>
        <label>Notas<Input v-model:value="form.notas" :maxlength="500" /></label>
      </Space>
    </Modal>
  </Card>
</template>
