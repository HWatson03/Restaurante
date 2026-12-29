<script lang="ts" setup>
import type { TableColumnsType } from 'ant-design-vue';

import { computed, onMounted, reactive, ref } from 'vue';

import {
  Button,
  Card,
  Input,
  InputNumber,
  message,
  Modal,
  Popconfirm,
  Select,
  SelectOption,
  Space,
  Table,
  Tag,
} from 'ant-design-vue';

import * as api from '#/api/restaurante/catalogo';
import { useSesionStore } from '#/store/sesion';
import { usePestanaActiva } from '#/utils/pestana-activa';
import { ejecutar, intentar, requerir } from '#/utils/restaurante';

defineOptions({ name: 'CatalogoUnidades' });

const pestanaActiva = usePestanaActiva();

const sesion = useSesionStore();
const puedeAdministrar = computed(() => sesion.tiene('unidades.administrar'));

const TIPOS: { etiqueta: string; valor: api.TipoUnidad }[] = [
  { etiqueta: 'Unidad (piezas)', valor: 'UNIDAD' },
  { etiqueta: 'Masa', valor: 'MASA' },
  { etiqueta: 'Volumen', valor: 'VOLUMEN' },
  { etiqueta: 'Otro', valor: 'OTRO' },
];

const cargando = ref(false);
const unidades = ref<api.Unidad[]>([]);
const modal = ref(false);
const editando = ref<api.Unidad | null>(null);
const guardando = ref(false);
const form = reactive({
  escala: 0 as number,
  nombre: '',
  simbolo: '',
  tipo: 'UNIDAD' as api.TipoUnidad,
});

async function cargar() {
  if (sesion.idSucursal === null) return;
  cargando.value = true;
  unidades.value =
    (await intentar(() => api.listarUnidades(requerir(sesion.idSucursal)))) ??
    [];
  cargando.value = false;
}

function abrir(unidad?: api.Unidad) {
  editando.value = unidad ?? null;
  Object.assign(form, {
    escala: unidad?.escala ?? 0,
    nombre: unidad?.nombre ?? '',
    simbolo: unidad?.simbolo ?? '',
    tipo: unidad?.tipo ?? 'UNIDAD',
  });
  modal.value = true;
}

async function guardar() {
  if (
    !form.nombre.trim() ||
    !form.simbolo.trim() ||
    sesion.idSucursal === null
  ) {
    message.warning('Nombre y símbolo son obligatorios.');
    return;
  }
  guardando.value = true;
  const body = {
    escala: Number(form.escala),
    nombre: form.nombre.trim(),
    simbolo: form.simbolo.trim(),
    tipo: form.tipo,
  };
  const res = await intentar(() =>
    api.guardarUnidad(
      requerir(sesion.idSucursal),
      body,
      editando.value?.idUnidadMedida,
    ),
  );
  guardando.value = false;
  if (res) {
    message.success('Unidad guardada');
    modal.value = false;
    await cargar();
  }
}

async function archivar(unidad: api.Unidad) {
  if (sesion.idSucursal === null) return;
  if (
    await ejecutar(() =>
      api.eliminarUnidad(unidad.idUnidadMedida, requerir(sesion.idSucursal)),
    )
  ) {
    message.success('Unidad archivada');
    await cargar();
  }
}

const columnas: TableColumnsType<api.Unidad> = [
  { dataIndex: 'nombre', key: 'nombre', title: 'Nombre' },
  { dataIndex: 'simbolo', key: 'simbolo', title: 'Símbolo', width: 110 },
  { key: 'tipo', title: 'Tipo', width: 140 },
  { dataIndex: 'escala', key: 'escala', title: 'Escala', width: 100 },
  { key: 'estado', title: 'Estado', width: 120 },
  { key: 'acciones', title: 'Acciones', width: 200 },
];

onMounted(() => {
  void cargar();
});
</script>

<template>
  <Card title="Unidades de medida">
    <template #extra>
      <Button v-if="puedeAdministrar" type="primary" @click="abrir()">
Nueva unidad
</Button>
    </template>
    <Table
      :columns="columnas"
      :data-source="unidades"
      :loading="cargando"
      :pagination="false"
      row-key="idUnidadMedida"
      size="middle"
    >
      <template #bodyCell="{ column, record }">
        <template v-if="column.key === 'tipo'">
          {{
            TIPOS.find((t) => t.valor === record.tipo)?.etiqueta ?? record.tipo
          }}
        </template>
        <template v-else-if="column.key === 'estado'">
          <Tag :color="record.activa ? 'green' : 'default'">
{{
            record.activa ? 'Activa' : 'Archivada'
          }}
</Tag>
        </template>
        <template v-else-if="column.key === 'acciones' && puedeAdministrar">
          <Space>
            <Button size="small" @click="abrir(record as api.Unidad)">
Editar
</Button>
            <Popconfirm
              title="¿Archivar esta unidad?"
              ok-text="Archivar"
              cancel-text="Cancelar"
              @confirm="archivar(record as api.Unidad)"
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
      :title="editando ? 'Editar unidad' : 'Nueva unidad'"
      :confirm-loading="guardando"
      ok-text="Guardar"
      cancel-text="Cancelar"
      @ok="guardar"
    >
      <Space direction="vertical" :size="12" style="width: 100%">
        <label>Nombre *<Input v-model:value="form.nombre" :maxlength="80" /></label>
        <label>Símbolo *<Input v-model:value="form.simbolo" :maxlength="16" /></label>
        <label>
          Tipo *
          <Select v-model:value="form.tipo" style="width: 100%">
            <SelectOption v-for="t in TIPOS" :key="t.valor" :value="t.valor">{{
              t.etiqueta
            }}</SelectOption>
          </Select>
        </label>
        <label>Escala (decimales)<InputNumber
            v-model:value="form.escala"
            :min="0"
            :max="6"
            style="width: 100%"
        /></label>
      </Space>
    </Modal>
  </Card>
</template>
