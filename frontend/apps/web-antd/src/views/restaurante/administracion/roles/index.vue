<script lang="ts" setup>
import type { TableColumnsType } from 'ant-design-vue';

import { computed, onMounted, reactive, ref } from 'vue';

import {
  Button,
  Card,
  Checkbox,
  CheckboxGroup,
  Col,
  Input,
  Modal,
  Popconfirm,
  Row,
  Space,
  Table,
  Tag,
  Typography,
  message,
} from 'ant-design-vue';

import * as api from '#/api/restaurante/acceso';
import { usePestanaActiva } from '#/utils/pestana-activa';
import { ejecutar, intentar } from '#/utils/restaurante';

defineOptions({ name: 'AdminRoles' });

const pestanaActiva = usePestanaActiva();

const cargando = ref(false);
const roles = ref<api.RolRespuesta[]>([]);
const catalogo = ref<api.PermisoVista[]>([]);

/** Permisos del catálogo agrupados por módulo, para mostrarlos en bloques. */
const modulos = computed(() => {
  const grupos = new Map<string, api.PermisoVista[]>();
  for (const permiso of catalogo.value) {
    const lista = grupos.get(permiso.modulo) ?? [];
    lista.push(permiso);
    grupos.set(permiso.modulo, lista);
  }
  return [...grupos.entries()].map(([modulo, permisos]) => ({
    modulo,
    permisos,
  }));
});

async function cargar() {
  cargando.value = true;
  const [lista, permisos] = await Promise.all([
    intentar(api.listarRoles),
    intentar(api.catalogoPermisos),
  ]);
  if (lista) roles.value = lista;
  if (permisos) catalogo.value = permisos;
  cargando.value = false;
}

const columnas: TableColumnsType<api.RolRespuesta> = [
  { dataIndex: 'nombre', key: 'nombre', title: 'Rol' },
  { dataIndex: 'descripcion', key: 'descripcion', title: 'Descripción' },
  { key: 'permisos', title: 'Permisos' },
  { key: 'acciones', title: 'Acciones', width: 260 },
];

/* ---------- Crear / editar datos ---------- */

const modal = ref(false);
const editando = ref<null | api.RolRespuesta>(null);
const guardando = ref(false);
const formulario = reactive({
  descripcion: '',
  nombre: '',
  permisos: [] as string[],
});

function abrirNuevo() {
  editando.value = null;
  Object.assign(formulario, { descripcion: '', nombre: '', permisos: [] });
  modal.value = true;
}

function abrirEditar(rol: api.RolRespuesta) {
  editando.value = rol;
  Object.assign(formulario, {
    descripcion: rol.descripcion ?? '',
    nombre: rol.nombre,
    permisos: [...rol.permisos],
  });
  modal.value = true;
}

async function guardar() {
  if (!formulario.nombre.trim()) {
    message.warning('El nombre del rol es obligatorio.');
    return;
  }
  guardando.value = true;
  let ok = false;
  if (editando.value) {
    // Datos y permisos son llamadas separadas en el backend.
    const idRol = editando.value.idRol;
    const datos = await ejecutar(() =>
      api.editarDatosRol(idRol, {
        descripcion: formulario.descripcion.trim() || undefined,
        nombre: formulario.nombre.trim(),
      }),
    );
    const permisos = datos
      ? await ejecutar(() =>
          api.reemplazarPermisosRol(idRol, formulario.permisos),
        )
      : false;
    ok = datos && permisos;
  } else {
    const creado = await intentar(() =>
      api.crearRol({
        descripcion: formulario.descripcion.trim() || undefined,
        nombre: formulario.nombre.trim(),
        permisos: formulario.permisos,
      }),
    );
    ok = creado !== undefined;
  }
  guardando.value = false;
  if (ok) {
    message.success(editando.value ? 'Rol actualizado' : 'Rol creado');
    modal.value = false;
    await cargar();
  }
}

/* ---------- Desactivar ---------- */

async function desactivar(rol: api.RolRespuesta) {
  if (await ejecutar(() => api.desactivarRol(rol.idRol))) {
    message.success(`Rol «${rol.nombre}» desactivado`);
    await cargar();
  }
}

onMounted(() => {
  void cargar();
});
</script>

<template>
  <Card title="Roles y permisos">
    <template #extra>
      <Button type="primary" @click="abrirNuevo">Nuevo rol</Button>
    </template>

    <Table
      :columns="columnas"
      :data-source="roles"
      :loading="cargando"
      :pagination="false"
      row-key="idRol"
      size="middle"
    >
      <template #bodyCell="{ column, record }">
        <template v-if="column.key === 'nombre'">
          {{ record.nombre }}
          <Tag v-if="record.protegido" color="gold">Protegido</Tag>
        </template>
        <template v-else-if="column.key === 'permisos'">
          <Typography.Text type="secondary">
            {{ record.permisos.length }} permiso(s)
          </Typography.Text>
        </template>
        <template v-else-if="column.key === 'acciones'">
          <Space>
            <Button
              size="small"
              @click="abrirEditar(record as api.RolRespuesta)"
              >Editar</Button
            >
            <Popconfirm
              v-if="!record.protegido"
              title="¿Desactivar este rol? Los usuarios que lo tengan dejarán de tener sus permisos."
              ok-text="Desactivar"
              cancel-text="Cancelar"
              @confirm="desactivar(record as api.RolRespuesta)"
            >
              <Button size="small" danger>Desactivar</Button>
            </Popconfirm>
          </Space>
        </template>
      </template>
    </Table>

    <Modal
      :open="pestanaActiva && modal"
      @update:open="modal = $event"
      :title="editando ? `Editar rol · ${editando.nombre}` : 'Nuevo rol'"
      :confirm-loading="guardando"
      ok-text="Guardar"
      cancel-text="Cancelar"
      width="760px"
      @ok="guardar"
    >
      <Space direction="vertical" :size="12" style="width: 100%">
        <label
          >Nombre *<Input v-model:value="formulario.nombre" :maxlength="80"
        /></label>
        <label
          >Descripción<Input
            v-model:value="formulario.descripcion"
            :maxlength="240"
        /></label>

        <div v-for="grupo in modulos" :key="grupo.modulo">
          <Typography.Title :level="5" style="margin-bottom: 4px">
            {{ grupo.modulo }}
          </Typography.Title>
          <CheckboxGroup
            v-model:value="formulario.permisos"
            style="width: 100%"
          >
            <Row>
              <Col
                v-for="permiso in grupo.permisos"
                :key="permiso.codigo"
                :span="12"
              >
                <Checkbox :value="permiso.codigo">
                  {{ permiso.nombre }}
                  <Typography.Text type="secondary" style="font-size: 12px">
                    ({{ permiso.codigo }})
                  </Typography.Text>
                </Checkbox>
              </Col>
            </Row>
          </CheckboxGroup>
        </div>
      </Space>
    </Modal>
  </Card>
</template>
