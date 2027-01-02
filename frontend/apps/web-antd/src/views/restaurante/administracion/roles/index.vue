<script lang="ts" setup>
import type { TableColumnsType } from 'ant-design-vue';

import { computed, onMounted, reactive, ref } from 'vue';

import { IconifyIcon } from '@vben/icons';

import {
  Button,
  Card,
  Checkbox,
  CheckboxGroup,
  Input,
  message,
  Modal,
  Popconfirm,
  Space,
  Table,
  Tag,
} from 'ant-design-vue';

import * as api from '#/api/restaurante/acceso';
import EncabezadoOperacion from '#/components/encabezado-operacion.vue';
import { usePestanaActiva } from '#/utils/pestana-activa';
import { ejecutar, intentar } from '#/utils/restaurante';

defineOptions({ name: 'AdminRoles' });

const pestanaActiva = usePestanaActiva();

const cargando = ref(false);
const roles = ref<api.RolRespuesta[]>([]);
const catalogo = ref<api.PermisoVista[]>([]);
const busquedaPermiso = ref('');

function normalizar(texto: string) {
  return texto
    .normalize('NFD')
    .replaceAll(/[\u0300-\u036f]/g, '')
    .toLocaleLowerCase('es')
    .trim();
}

const PERMISOS_EXCLUSIVOS_JEFE = new Set(['usuarios.suplantar']);
const catalogoEditable = computed(() =>
  catalogo.value.filter((p) => !PERMISOS_EXCLUSIVOS_JEFE.has(p.codigo)),
);

/** Permisos del catálogo agrupados por módulo, filtrables por texto. */
const modulos = computed(() => {
  const termino = normalizar(busquedaPermiso.value);
  const grupos = new Map<string, api.PermisoVista[]>();
  for (const permiso of catalogoEditable.value) {
    if (termino) {
      const texto = normalizar(
        `${permiso.modulo} ${permiso.nombre} ${permiso.codigo}`,
      );
      if (!texto.includes(termino)) continue;
    }
    const lista = grupos.get(permiso.modulo) ?? [];
    lista.push(permiso);
    grupos.set(permiso.modulo, lista);
  }
  return [...grupos.entries()]
    .map(([modulo, permisos]) => ({ modulo, permisos }))
    .sort((a, b) => a.modulo.localeCompare(b.modulo, 'es'));
});

const moduloPorCodigo = computed(
  () => new Map(catalogo.value.map((p) => [p.codigo, p.modulo])),
);

function modulosDeRol(permisos: string[]) {
  const vistos = new Set<string>();
  for (const codigo of permisos) {
    const mod = moduloPorCodigo.value.get(codigo) ?? codigo.split('.')[0];
    if (mod) vistos.add(mod);
  }
  return [...vistos].sort((a, b) => a.localeCompare(b, 'es'));
}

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
  { dataIndex: 'nombre', key: 'nombre', title: 'Rol', width: 220 },
  { dataIndex: 'descripcion', key: 'descripcion', title: 'Descripción' },
  { key: 'permisos', title: 'Permisos y módulos', width: 280 },
  { key: 'acciones', title: 'Acciones', width: 200 },
];

/* ---------- Crear / editar ---------- */

const modal = ref(false);
const editando = ref<null | api.RolRespuesta>(null);
const guardando = ref(false);
const errorNombre = ref('');
const formulario = reactive({
  descripcion: '',
  nombre: '',
  permisos: [] as string[],
});

function abrirNuevo() {
  editando.value = null;
  busquedaPermiso.value = '';
  errorNombre.value = '';
  Object.assign(formulario, { descripcion: '', nombre: '', permisos: [] });
  modal.value = true;
}

function abrirEditar(rol: api.RolRespuesta) {
  editando.value = rol;
  busquedaPermiso.value = '';
  errorNombre.value = '';
  Object.assign(formulario, {
    descripcion: rol.descripcion ?? '',
    nombre: rol.nombre,
    permisos: rol.permisos.filter((c) => !PERMISOS_EXCLUSIVOS_JEFE.has(c)),
  });
  modal.value = true;
}

function validarNombreRol(): string {
  const nombre = formulario.nombre.trim();
  if (!nombre) return 'El nombre del rol es obligatorio.';
  const normalizado = normalizar(nombre);
  const duplicado = roles.value.some(
    (r) =>
      r.idRol !== editando.value?.idRol &&
      normalizar(r.nombre) === normalizado,
  );
  if (duplicado) {
    return `Ya existe un rol llamado «${nombre}». Elige otro nombre.`;
  }
  return '';
}

function cerrarModal() {
  if (guardando.value) return;
  modal.value = false;
}

function seleccionadosEnModulo(permisos: api.PermisoVista[]) {
  const activos = new Set(formulario.permisos);
  return permisos.filter((p) => activos.has(p.codigo)).length;
}

function alternarModulo(permisos: api.PermisoVista[]) {
  const codigos = permisos.map((p) => p.codigo);
  const activos = new Set(formulario.permisos);
  const todosMarcados = codigos.every((c) => activos.has(c));
  if (todosMarcados) {
    formulario.permisos = formulario.permisos.filter(
      (c) => !codigos.includes(c),
    );
  } else {
    for (const c of codigos) activos.add(c);
    formulario.permisos = [...activos];
  }
}

async function guardar() {
  if (guardando.value) return;
  const error = validarNombreRol();
  errorNombre.value = error;
  if (error) {
    message.warning(error);
    return;
  }
  const permisosAEnviar = formulario.permisos.filter(
    (c) => !PERMISOS_EXCLUSIVOS_JEFE.has(c),
  );
  guardando.value = true;
  let ok = false;
  if (editando.value) {
    const idRol = editando.value.idRol;
    const datos = await ejecutar(() =>
      api.editarDatosRol(idRol, {
        descripcion: formulario.descripcion.trim() || undefined,
        nombre: formulario.nombre.trim(),
      }),
    );
    const permisos = datos
      ? await ejecutar(() =>
          api.reemplazarPermisosRol(idRol, permisosAEnviar),
        )
      : false;
    ok = datos && permisos;
  } else {
    const creado = await intentar(() =>
      api.crearRol({
        descripcion: formulario.descripcion.trim() || undefined,
        nombre: formulario.nombre.trim(),
        permisos: permisosAEnviar,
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
  <Space direction="vertical" :size="16" style="width: 100%">
    <EncabezadoOperacion
      titulo="Roles y permisos"
      icono="lucide:key-round"
      detalle="Crea roles a medida y asigna permisos por módulo y acción."
    />

    <Card title="Roles configurados">
      <template #extra>
        <Space>
          <Button :loading="cargando" @click="cargar">Actualizar</Button>
          <Button type="primary" @click="abrirNuevo">Nuevo rol</Button>
        </Space>
      </template>

      <Table
        :columns="columnas"
        :data-source="roles"
        :loading="cargando"
        :pagination="false"
        :scroll="{ x: 720 }"
        row-key="idRol"
        size="middle"
      >
        <template #bodyCell="{ column, record }">
          <template v-if="column.key === 'nombre'">
            <span class="font-medium">{{ record.nombre }}</span>
            <Tag v-if="record.protegido" color="gold" class="ml-2">
              Protegido
            </Tag>
          </template>
          <template v-else-if="column.key === 'permisos'">
            <div class="flex flex-wrap items-center gap-1">
              <Tag color="blue" class="!m-0">
                {{ record.permisos.length }} permiso(s)
              </Tag>
              <Tag
                v-for="mod in modulosDeRol(record.permisos).slice(0, 4)"
                :key="mod"
                class="!m-0"
              >
                {{ mod }}
              </Tag>
              <span
                v-if="modulosDeRol(record.permisos).length > 4"
                class="text-xs text-muted-foreground"
              >
                +{{ modulosDeRol(record.permisos).length - 4 }}
              </span>
            </div>
          </template>
          <template v-else-if="column.key === 'acciones'">
            <Space>
              <Button
                size="small"
                @click="abrirEditar(record as api.RolRespuesta)"
              >
                Editar
              </Button>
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
    </Card>

    <Modal
      :open="pestanaActiva && modal"
      :closable="false"
      :mask-closable="false"
      :keyboard="!guardando"
      wrap-class-name="modal-admin-roles"
      width="min(840px, calc(100vw - 32px))"
      centered
      @cancel="cerrarModal"
    >
      <template #title>
        <div class="flex items-start justify-between gap-4">
          <div class="min-w-0">
            <h2 class="text-base font-semibold">
              {{ editando ? `Editar rol · ${editando.nombre}` : 'Nuevo rol' }}
            </h2>
            <p class="mt-1 text-sm font-normal text-muted-foreground">
              Marca solo los permisos necesarios para este puesto. Los cambios se aplican en la siguiente petición.
            </p>
          </div>
          <button
            type="button"
            class="cerrar-modal-admin"
            aria-label="Cerrar"
            title="Cerrar (Esc)"
            :disabled="guardando"
            @click="cerrarModal"
          >
            <IconifyIcon icon="lucide:x" class="size-5" aria-hidden="true" />
          </button>
        </div>
      </template>

      <form id="formulario-rol-admin" class="space-y-4" @submit.prevent="guardar">
        <fieldset :disabled="guardando" class="space-y-4">
          <div class="grid grid-cols-1 gap-3 sm:grid-cols-2">
            <label class="grid gap-1 text-sm">
              <span class="font-medium">Nombre *</span>
              <Input
                v-model:value="formulario.nombre"
                :maxlength="80"
                :status="errorNombre ? 'error' : undefined"
                placeholder="Ej.: Cajero, Cocinero"
                @input="errorNombre = validarNombreRol()"
              />
              <span v-if="errorNombre" class="text-xs text-destructive" role="alert">
                {{ errorNombre }}
              </span>
            </label>
            <label class="grid gap-1 text-sm">
              <span class="font-medium">Descripción</span>
              <Input v-model:value="formulario.descripcion" :maxlength="240" placeholder="Responsabilidad del rol" />
            </label>
          </div>

          <div class="flex flex-wrap items-center justify-between gap-3">
            <Input
              v-model:value="busquedaPermiso"
              allow-clear
              placeholder="Buscar permiso o módulo…"
              aria-label="Buscar permiso"
              style="max-width: 340px"
            >
              <template #prefix>
                <IconifyIcon icon="lucide:search" class="text-muted-foreground" aria-hidden="true" />
              </template>
            </Input>
            <Tag color="blue" class="!m-0">
              {{ formulario.permisos.length }} de {{ catalogoEditable.length }} seleccionados
            </Tag>
          </div>

          <div class="space-y-3">
            <section
              v-for="grupo in modulos"
              :key="grupo.modulo"
              class="rounded-xl border border-border p-3"
            >
              <header class="mb-2 flex flex-wrap items-center justify-between gap-2 border-b border-border pb-2">
                <div class="flex items-center gap-2">
                  <h3 class="text-sm font-semibold capitalize">{{ grupo.modulo }}</h3>
                  <Tag class="!m-0">
                    {{ seleccionadosEnModulo(grupo.permisos) }}/{{ grupo.permisos.length }}
                  </Tag>
                </div>
                <Button
                  size="small"
                  @click="alternarModulo(grupo.permisos)"
                >
                  {{
                    seleccionadosEnModulo(grupo.permisos) === grupo.permisos.length
                      ? 'Quitar todo'
                      : 'Marcar todo'
                  }}
                </Button>
              </header>
              <CheckboxGroup v-model:value="formulario.permisos" style="width: 100%">
                <div class="grid grid-cols-1 gap-2 sm:grid-cols-2">
                  <Checkbox
                    v-for="permiso in grupo.permisos"
                    :key="permiso.codigo"
                    :value="permiso.codigo"
                    class="!ml-0"
                  >
                    <span class="text-sm">{{ permiso.nombre }}</span>
                    <span class="ml-1 text-xs text-muted-foreground">({{ permiso.codigo }})</span>
                  </Checkbox>
                </div>
              </CheckboxGroup>
            </section>
            <p v-if="!modulos.length" class="py-4 text-center text-sm text-muted-foreground">
              No hay permisos que coincidan con «{{ busquedaPermiso }}».
            </p>
          </div>
        </fieldset>
      </form>

      <template #footer>
        <div class="flex flex-wrap items-center justify-between gap-3">
          <span class="text-xs text-muted-foreground">
            Cada permiso controla el acceso directo a sus endpoints en el servidor.
          </span>
          <Button
            type="primary"
            html-type="submit"
            form="formulario-rol-admin"
            :loading="guardando"
          >
            {{ editando ? 'Guardar cambios' : 'Crear rol' }}
          </Button>
        </div>
      </template>
    </Modal>
  </Space>
</template>

<style scoped>
:global(.modal-admin-roles .ant-modal-content) { display: flex; flex-direction: column; max-height: calc(100dvh - 32px); padding: 0; overflow: hidden; }
:global(.modal-admin-roles .ant-modal-header) { flex-shrink: 0; margin: 0; padding: 18px 24px; border-bottom: 1px solid hsl(var(--border)); background: hsl(var(--accent)); }
:global(.modal-admin-roles .ant-modal-body) { min-height: 0; padding: 20px 24px; overflow-y: auto; }
:global(.modal-admin-roles .ant-modal-footer) { flex-shrink: 0; margin: 0; padding: 14px 24px; border-top: 1px solid hsl(var(--border)); }
.cerrar-modal-admin { display: flex; flex-shrink: 0; align-items: center; justify-content: center; width: 34px; height: 34px; border: 1px solid hsl(var(--destructive) / 50%); border-radius: 8px; color: hsl(var(--destructive)); background: hsl(var(--destructive) / 10%); }
.cerrar-modal-admin:hover:not(:disabled) { border-color: hsl(var(--destructive)); color: white; background: hsl(var(--destructive)); }
.cerrar-modal-admin:focus-visible { outline: 2px solid hsl(var(--destructive)); outline-offset: 2px; }
.cerrar-modal-admin:disabled { cursor: not-allowed; opacity: .5; }
@media (max-width: 575px) { :global(.modal-admin-roles .ant-modal-header), :global(.modal-admin-roles .ant-modal-body), :global(.modal-admin-roles .ant-modal-footer) { padding: 14px; } }
</style>
