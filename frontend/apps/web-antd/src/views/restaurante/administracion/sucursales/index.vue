<script lang="ts" setup>
import type { TableColumnsType } from 'ant-design-vue';

import { onMounted, ref } from 'vue';

import {
  Button,
  Card,
  Input,
  Modal,
  Table,
  Tag,
  message,
} from 'ant-design-vue';

import * as api from '#/api/restaurante/acceso';
import { usePestanaActiva } from '#/utils/pestana-activa';
import { intentar } from '#/utils/restaurante';

defineOptions({ name: 'AdminSucursales' });

const pestanaActiva = usePestanaActiva();

const cargando = ref(false);
const sucursales = ref<api.SucursalRespuesta[]>([]);
const modal = ref(false);
const nombre = ref('');
const guardando = ref(false);

async function cargar() {
  cargando.value = true;
  sucursales.value = (await intentar(api.listarSucursales)) ?? [];
  cargando.value = false;
}

async function guardar() {
  if (!nombre.value.trim()) {
    message.warning('El nombre de la sucursal es obligatorio.');
    return;
  }
  guardando.value = true;
  const creada = await intentar(() => api.crearSucursal(nombre.value.trim()));
  guardando.value = false;
  if (creada) {
    message.success(`Sucursal «${creada.nombre}» creada`);
    modal.value = false;
    nombre.value = '';
    await cargar();
  }
}

const columnas: TableColumnsType<api.SucursalRespuesta> = [
  { dataIndex: 'idSucursal', key: 'idSucursal', title: 'ID', width: 90 },
  { dataIndex: 'nombre', key: 'nombre', title: 'Nombre' },
  { key: 'estado', title: 'Estado', width: 140 },
];

onMounted(() => {
  void cargar();
});
</script>

<template>
  <Card title="Sucursales">
    <template #extra>
      <Button type="primary" @click="modal = true">Nueva sucursal</Button>
    </template>
    <Table
      :columns="columnas"
      :data-source="sucursales"
      :loading="cargando"
      :pagination="false"
      row-key="idSucursal"
      size="middle"
    >
      <template #bodyCell="{ column, record }">
        <template v-if="column.key === 'estado'">
          <Tag :color="record.activa ? 'green' : 'default'">
            {{ record.activa ? 'Activa' : 'Inactiva' }}
          </Tag>
        </template>
      </template>
    </Table>

    <Modal
      :open="pestanaActiva && modal"
      @update:open="modal = $event"
      title="Nueva sucursal"
      :confirm-loading="guardando"
      ok-text="Crear"
      cancel-text="Cancelar"
      @ok="guardar"
    >
      <label>Nombre *<Input v-model:value="nombre" :maxlength="120" /></label>
    </Modal>
  </Card>
</template>
