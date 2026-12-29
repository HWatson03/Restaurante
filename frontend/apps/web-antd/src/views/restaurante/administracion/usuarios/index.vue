<script lang="ts" setup>
import type { TableColumnsType } from 'ant-design-vue';

import { computed, onMounted, reactive, ref, watch } from 'vue';

import {
  Alert,
  Button,
  Card,
  Descriptions,
  Drawer,
  Input,
  message,
  Modal,
  Popconfirm,
  Select,
  SelectOption,
  Space,
  Switch,
  Table,
  Tag,
  Tooltip,
} from 'ant-design-vue';
import Swal from 'sweetalert2';

import * as api from '#/api/restaurante/acceso';
import { useAuthStore } from '#/store/auth';
import { useSesionStore } from '#/store/sesion';
import {
  apellidosSonValidos,
  ciEsValido,
  correoEsValido,
  nombresSonValidos,
  telefonoEsValido,
} from '#/utils/persona-validacion';
import { usePestanaActiva } from '#/utils/pestana-activa';
import { ejecutar, intentar, requerir } from '#/utils/restaurante';

defineOptions({ name: 'AdminUsuarios' });

const pestanaActiva = usePestanaActiva();

const sesion = useSesionStore();
const puedeAdministrar = computed(() => sesion.tiene('usuarios.administrar'));
const puedeSucursales = computed(() => sesion.tiene('sucursales.administrar'));
const puedeExcepciones = computed(() => sesion.tiene('permisos.asignar'));
const puedeRoles = computed(() => sesion.tiene('roles.administrar'));
// Solo el jefe del sistema tiene este permiso; el servidor lo vuelve a exigir.
const puedeSuplantar = computed(() => sesion.tiene('usuarios.suplantar'));
const authStore = useAuthStore();

async function entrarComoUsuario(usuario: api.UsuarioRespuesta) {
  try {
    await authStore.entrarComo(usuario.idUsuario, requerir(sesion.idSucursal));
  } catch {
    // El cliente HTTP ya muestra el motivo (por ejemplo, sin asignación en la sucursal).
  }
}

/* ---------- Listado ---------- */

const cargando = ref(false);
const soloActivos = ref(true);
const pagina = ref(0);
const tamano = ref(20);
const listado = ref<api.Pagina<api.UsuarioRespuesta>>({
  contenido: [],
  pagina: 0,
  primera: true,
  tamano: 20,
  totalElementos: 0,
  totalPaginas: 0,
  ultima: true,
});

async function cargarUsuarios() {
  cargando.value = true;
  const res = await intentar(() =>
    api.listarUsuarios({
      activo: soloActivos.value,
      pagina: pagina.value,
      tamano: tamano.value,
    }),
  );
  if (res) listado.value = res;
  cargando.value = false;
}

watch(soloActivos, () => {
  pagina.value = 0;
  void cargarUsuarios();
});

const columnas: TableColumnsType<api.UsuarioRespuesta> = [
  { dataIndex: 'nombreUsuario', key: 'nombreUsuario', title: 'Usuario' },
  { dataIndex: 'nombreCompleto', key: 'nombreCompleto', title: 'Nombre' },
  {
    key: 'ci',
    title: 'CI',
    customRender: ({ record }) => record.persona?.ci ?? '—',
  },
  {
    dataIndex: 'activo',
    key: 'activo',
    title: 'Estado',
    customRender: ({ record }) => (record.activo ? 'Activo' : 'Inactivo'),
  },
  { key: 'acciones', title: 'Acciones', width: 340 },
];

async function cambiarEstado(usuario: api.UsuarioRespuesta, activo: boolean) {
  if (
    await ejecutar(() => api.cambiarEstadoUsuario(usuario.idUsuario, activo))
  ) {
    message.success(activo ? 'Usuario activado' : 'Usuario desactivado');
    await cargarUsuarios();
  }
}

/* ---------- Alta de usuario ---------- */

const modalAlta = ref(false);
const guardando = ref(false);
const sucursales = ref<api.SucursalRespuesta[]>([]);
const roles = ref<api.RolRespuesta[]>([]);

const formAlta = reactive({
  ci: '',
  email: '',
  idRol: undefined as number | undefined,
  idSucursal: undefined as number | undefined,
  materno: '',
  nombres: '',
  nombreUsuario: '',
  passwordTemporal: '',
  paterno: '',
  telefono: '',
});

const erroresPersonaAlta = computed(() => ({
  ci: ciEsValido(formAlta.ci) ? '' : 'Use solo dígitos y guiones.',
  nombres: nombresSonValidos(formAlta.nombres)
    ? ''
    : 'Use solo letras y espacios entre palabras.',
  paterno: apellidosSonValidos(formAlta.paterno, formAlta.materno)
    ? ''
    : 'Indique al menos un apellido.',
  materno: apellidosSonValidos(formAlta.paterno, formAlta.materno)
    ? ''
    : 'Indique al menos un apellido.',
  email: correoEsValido(formAlta.email) ? '' : 'Debe terminar en @gmail.com.',
  telefono: telefonoEsValido(formAlta.telefono)
    ? ''
    : 'Use entre 8 y 40 dígitos.',
}));
const camposTocadosAlta = ref(new Set<string>());
const intentoEnvioAlta = ref(false);

function marcarTocadoAlta(campo: string) {
  camposTocadosAlta.value.add(campo);
}

function errorVisibleAlta(campo: keyof typeof erroresPersonaAlta.value) {
  const esApellido = campo === 'paterno' || campo === 'materno';
  const apellidoTocado =
    camposTocadosAlta.value.has('paterno') || camposTocadosAlta.value.has('materno');
  return intentoEnvioAlta.value || camposTocadosAlta.value.has(campo) ||
    (esApellido && apellidoTocado)
    ? erroresPersonaAlta.value[campo]
    : '';
}

async function abrirAlta() {
  Object.assign(formAlta, {
    ci: '',
    email: '',
    idRol: undefined,
    idSucursal: sesion.idSucursal ?? undefined,
    materno: '',
    nombres: '',
    nombreUsuario: '',
    passwordTemporal: '',
    paterno: '',
    telefono: '',
  });
  camposTocadosAlta.value.clear();
  intentoEnvioAlta.value = false;
  // Sucursales y roles requieren permisos propios; sin ellos solo se usa la sucursal actual.
  if (puedeSucursales.value)
    sucursales.value = (await intentar(api.listarSucursales)) ?? [];
  if (puedeRoles.value) roles.value = (await intentar(api.listarRoles)) ?? [];
  modalAlta.value = true;
}

async function guardarAlta() {
  intentoEnvioAlta.value = true;
  const invalidos = Object.entries(erroresPersonaAlta.value)
    .filter(([, error]) => error)
    .map(([campo]) => campo);
  if (invalidos.length) {
    const etiquetas: Record<string, string> = {
      ci: 'CI',
      nombres: 'nombres',
      paterno: 'apellido paterno',
      materno: 'apellido materno',
      email: 'correo',
      telefono: 'teléfono',
    };
    await Swal.fire({
      icon: 'error',
      title: 'Revisa los datos de la persona',
      text: `Corrige estos campos: ${invalidos.map((campo) => etiquetas[campo] ?? campo).join(', ')}.`,
    });
    return;
  }
  if (
    !formAlta.nombreUsuario.trim() ||
    !formAlta.ci.trim() ||
    !formAlta.nombres.trim()
  ) {
    message.warning('Complete usuario, CI y nombres.');
    return;
  }
  if (formAlta.passwordTemporal.length < 12) {
    message.warning(
      'La contraseña temporal debe tener al menos 12 caracteres.',
    );
    return;
  }
  if (!formAlta.idSucursal || !formAlta.idRol) {
    message.warning('Seleccione sucursal y rol.');
    return;
  }
  guardando.value = true;
  const res = await intentar(() =>
    api.crearUsuario({
      idRol: requerir(formAlta.idRol),
      idSucursal: requerir(formAlta.idSucursal),
      nombreUsuario: formAlta.nombreUsuario.trim(),
      passwordTemporal: formAlta.passwordTemporal,
      persona: {
        ci: formAlta.ci.trim(),
        email: formAlta.email.trim() || undefined,
        materno: formAlta.materno.trim() || undefined,
        nombres: formAlta.nombres.trim(),
        paterno: formAlta.paterno.trim() || undefined,
        telefono: formAlta.telefono.trim() || undefined,
      },
    }),
  );
  guardando.value = false;
  if (res) {
    message.success(
      `Usuario ${res.nombreUsuario} creado. Deberá cambiar la contraseña al ingresar.`,
    );
    modalAlta.value = false;
    await cargarUsuarios();
  }
}

/* ---------- Contraseña temporal ---------- */

const modalPassword = ref(false);
const usuarioPassword = ref<api.UsuarioRespuesta | null>(null);
const passwordNueva = ref('');

function abrirPassword(usuario: api.UsuarioRespuesta) {
  usuarioPassword.value = usuario;
  passwordNueva.value = '';
  modalPassword.value = true;
}

async function guardarPassword() {
  if (!usuarioPassword.value) return;
  if (passwordNueva.value.length < 12) {
    message.warning(
      'La contraseña temporal debe tener al menos 12 caracteres.',
    );
    return;
  }
  if (
    await ejecutar(() =>
      api.restablecerPasswordUsuario(
        requerir(usuarioPassword.value).idUsuario,
        passwordNueva.value,
      ),
    )
  ) {
    message.success(
      'Contraseña temporal asignada. Se cerraron sus sesiones abiertas.',
    );
    modalPassword.value = false;
  }
}

/* ---------- Sucursales, roles y excepciones ---------- */

const drawerSucursales = ref(false);
const usuarioSel = ref<api.UsuarioRespuesta | null>(null);
const asignaciones = ref<api.AsignacionSucursal[]>([]);
const nuevaAsignacion = reactive({
  idRol: undefined as number | undefined,
  idSucursal: undefined as number | undefined,
});

const sucursalDetalle = ref<null | number>(null);
const detallePermisos = ref<api.DetallePermisosUsuario | null>(null);

async function abrirSucursales(usuario: api.UsuarioRespuesta) {
  usuarioSel.value = usuario;
  detallePermisos.value = null;
  sucursalDetalle.value = null;
  drawerSucursales.value = true;
  if (puedeSucursales.value)
    sucursales.value =
      (await intentar(api.listarSucursales)) ?? sucursales.value;
  if (puedeRoles.value)
    roles.value = (await intentar(api.listarRoles)) ?? roles.value;
  await recargarAsignaciones();
}

async function recargarAsignaciones() {
  if (!usuarioSel.value) return;
  asignaciones.value =
    (await intentar(() =>
      api.asignacionesUsuario(requerir(usuarioSel.value).idUsuario),
    )) ?? [];
}

async function agregarAsignacion() {
  if (
    !usuarioSel.value ||
    !nuevaAsignacion.idSucursal ||
    !nuevaAsignacion.idRol
  ) {
    message.warning('Seleccione sucursal y rol.');
    return;
  }
  if (
    await ejecutar(() =>
      api.agregarSucursalUsuario(
        requerir(usuarioSel.value).idUsuario,
        requerir(nuevaAsignacion.idSucursal),
        requerir(nuevaAsignacion.idRol),
      ),
    )
  ) {
    message.success('Sucursal asignada');
    nuevaAsignacion.idSucursal = undefined;
    nuevaAsignacion.idRol = undefined;
    await recargarAsignaciones();
  }
}

async function cambiarRol(asignacion: api.AsignacionSucursal, idRol: number) {
  if (!usuarioSel.value) return;
  if (
    await ejecutar(() =>
      api.cambiarRolSucursal(
        requerir(usuarioSel.value).idUsuario,
        asignacion.idSucursal,
        idRol,
      ),
    )
  ) {
    message.success('Rol actualizado');
    await recargarAsignaciones();
  }
}

async function operativa(asignacion: api.AsignacionSucursal) {
  if (!usuarioSel.value) return;
  if (
    await ejecutar(() =>
      api.marcarSucursalOperativa(
        requerir(usuarioSel.value).idUsuario,
        asignacion.idSucursal,
      ),
    )
  ) {
    message.success(
      `«${asignacion.nombreSucursal}» es ahora la sucursal operativa`,
    );
    await recargarAsignaciones();
  }
}

async function quitar(asignacion: api.AsignacionSucursal) {
  if (!usuarioSel.value) return;
  if (
    await ejecutar(() =>
      api.quitarSucursalUsuario(
        requerir(usuarioSel.value).idUsuario,
        asignacion.idSucursal,
      ),
    )
  ) {
    message.success('Asignación quitada');
    await recargarAsignaciones();
  }
}

async function verPermisos(idSucursal: number) {
  if (!usuarioSel.value) return;
  sucursalDetalle.value = idSucursal;
  detallePermisos.value =
    (await intentar(() =>
      api.permisosUsuarioEnSucursal(
        requerir(usuarioSel.value).idUsuario,
        idSucursal,
      ),
    )) ?? null;
}

async function cambiarExcepcion(permiso: string, efecto: api.EfectoExcepcion) {
  if (!usuarioSel.value || sucursalDetalle.value === null) return;
  if (
    await ejecutar(() =>
      api.cambiarExcepcion(
        requerir(usuarioSel.value).idUsuario,
        requerir(sucursalDetalle.value),
        permiso,
        efecto,
      ),
    )
  ) {
    message.success(
      'Excepción actualizada. El usuario debe volver a iniciar sesión.',
    );
    await verPermisos(requerir(sucursalDetalle.value));
  }
}

const columnasPermisos: TableColumnsType<api.PermisoEfectivo> = [
  { dataIndex: 'modulo', key: 'modulo', title: 'Módulo' },
  { dataIndex: 'descripcion', key: 'descripcion', title: 'Permiso' },
  { key: 'estado', title: 'Efectivo' },
  { key: 'excepcion', title: 'Excepción' },
];

onMounted(() => {
  void cargarUsuarios();
});
</script>

<template>
  <Space direction="vertical" :size="16" style="width: 100%">
    <Card title="Usuarios">
      <template #extra>
        <Space>
          <span>Solo activos</span>
          <Switch v-model:checked="soloActivos" />
          <Button v-if="puedeAdministrar" type="primary" @click="abrirAlta">
            Nuevo usuario
          </Button>
        </Space>
      </template>

      <Table
        :columns="columnas"
        :data-source="listado.contenido"
        :loading="cargando"
        :pagination="{
          current: listado.pagina + 1,
          pageSize: tamano,
          total: listado.totalElementos,
          showSizeChanger: false,
          onChange: (p: number) => {
            pagina = p - 1;
            cargarUsuarios();
          },
        }"
        row-key="idUsuario"
        size="middle"
      >
        <template #bodyCell="{ column, record }">
          <template v-if="column.key === 'activo'">
            <Tag :color="record.activo ? 'green' : 'default'">
              {{ record.activo ? 'Activo' : 'Inactivo' }}
            </Tag>
          </template>
          <template v-else-if="column.key === 'acciones'">
            <Space wrap>
              <Button
                size="small"
                @click="abrirSucursales(record as api.UsuarioRespuesta)"
              >
                Sucursales y permisos
              </Button>
              <Popconfirm
                v-if="
                  puedeSuplantar &&
                  record.activo &&
                  record.idUsuario !== sesion.identidad?.idUsuario
                "
                :title="`¿Entrar como ${record.nombreUsuario} sin contraseña? Quedará registrado.`"
                ok-text="Entrar"
                cancel-text="Cancelar"
                @confirm="entrarComoUsuario(record as api.UsuarioRespuesta)"
              >
                <Button size="small" danger>Entrar como</Button>
              </Popconfirm>
              <template v-if="puedeAdministrar">
                <Button
                  size="small"
                  @click="abrirPassword(record as api.UsuarioRespuesta)"
                >
                  Contraseña temporal
                </Button>
                <Popconfirm
                  :title="
                    record.activo
                      ? '¿Desactivar este usuario?'
                      : '¿Activar este usuario?'
                  "
                  ok-text="Sí"
                  cancel-text="No"
                  @confirm="
                    cambiarEstado(
                      record as api.UsuarioRespuesta,
                      !record.activo,
                    )
                  "
                >
                  <Button size="small" :danger="record.activo">
                    {{ record.activo ? 'Desactivar' : 'Activar' }}
                  </Button>
                </Popconfirm>
              </template>
            </Space>
          </template>
        </template>
      </Table>
    </Card>

    <!-- Alta de usuario -->
    <Modal
      :open="pestanaActiva && modalAlta"
      @update:open="modalAlta = $event"
      title="Nuevo usuario"
      :confirm-loading="guardando"
      ok-text="Crear usuario"
      cancel-text="Cancelar"
      width="640px"
      @ok="guardarAlta"
    >
      <Alert
        type="info"
        show-icon
        class="mb-4"
        message="Se crea una persona nueva. El usuario deberá cambiar la contraseña temporal en su primer ingreso."
      />
      <div class="grid grid-cols-2 gap-3">
        <label>Usuario *<Input
            v-model:value="formAlta.nombreUsuario"
            :maxlength="80"
        /></label>
        <label>CI *<Input v-model:value="formAlta.ci" :maxlength="30" :status="errorVisibleAlta('ci') ? 'error' : undefined" :class="{ 'dato-persona-invalido': errorVisibleAlta('ci') }" @blur="marcarTocadoAlta('ci')" @input="marcarTocadoAlta('ci')" /><span v-if="errorVisibleAlta('ci')" class="text-xs text-red-600">{{ errorVisibleAlta('ci') }}</span></label>
        <label>Nombres *<Input v-model:value="formAlta.nombres" :maxlength="120" :status="errorVisibleAlta('nombres') ? 'error' : undefined" :class="{ 'dato-persona-invalido': errorVisibleAlta('nombres') }" @blur="marcarTocadoAlta('nombres')" @input="marcarTocadoAlta('nombres')" /><span v-if="errorVisibleAlta('nombres')" class="text-xs text-red-600">{{ errorVisibleAlta('nombres') }}</span></label>
        <label>Apellido paterno<Input
            v-model:value="formAlta.paterno"
            :maxlength="80"
            :status="errorVisibleAlta('paterno') ? 'error' : undefined"
            :class="{ 'dato-persona-invalido': errorVisibleAlta('paterno') }"
            @blur="marcarTocadoAlta('paterno')"
            @input="marcarTocadoAlta('paterno')"
        /><span v-if="errorVisibleAlta('paterno')" class="text-xs text-red-600">{{ errorVisibleAlta('paterno') }}</span></label>
        <label>Apellido materno<Input
            v-model:value="formAlta.materno"
            :maxlength="80"
            :status="errorVisibleAlta('materno') ? 'error' : undefined"
            :class="{ 'dato-persona-invalido': errorVisibleAlta('materno') }"
            @blur="marcarTocadoAlta('materno')"
            @input="marcarTocadoAlta('materno')"
        /><span v-if="errorVisibleAlta('materno')" class="text-xs text-red-600">{{ errorVisibleAlta('materno') }}</span></label>
        <label>Teléfono<Input v-model:value="formAlta.telefono" :maxlength="40" :status="errorVisibleAlta('telefono') ? 'error' : undefined" :class="{ 'dato-persona-invalido': errorVisibleAlta('telefono') }" @blur="marcarTocadoAlta('telefono')" @input="marcarTocadoAlta('telefono')" /><span v-if="errorVisibleAlta('telefono')" class="text-xs text-red-600">{{ errorVisibleAlta('telefono') }}</span></label>
        <label>Correo<Input v-model:value="formAlta.email" :maxlength="160" :status="errorVisibleAlta('email') ? 'error' : undefined" :class="{ 'dato-persona-invalido': errorVisibleAlta('email') }" @blur="marcarTocadoAlta('email')" @input="marcarTocadoAlta('email')" /><span v-if="errorVisibleAlta('email')" class="text-xs text-red-600">{{ errorVisibleAlta('email') }}</span></label>
        <label>
          Contraseña temporal *
          <Input.Password
            v-model:value="formAlta.passwordTemporal"
            :maxlength="72"
          />
        </label>
        <label>
          Sucursal *
          <Select v-model:value="formAlta.idSucursal" placeholder="Sucursal">
            <SelectOption
              v-for="s in sucursales"
              :key="s.idSucursal"
              :value="s.idSucursal"
            >
              {{ s.nombre }}
            </SelectOption>
          </Select>
        </label>
        <label>
          Rol *
          <Select v-model:value="formAlta.idRol" placeholder="Rol">
            <SelectOption v-for="r in roles" :key="r.idRol" :value="r.idRol">
              {{ r.nombre }}
            </SelectOption>
          </Select>
        </label>
      </div>
    </Modal>

    <!-- Contraseña temporal -->
    <Modal
      :open="pestanaActiva && modalPassword"
      @update:open="modalPassword = $event"
      :title="`Contraseña temporal · ${usuarioPassword?.nombreUsuario ?? ''}`"
      ok-text="Asignar"
      cancel-text="Cancelar"
      @ok="guardarPassword"
    >
      <p class="mb-2">
        El usuario deberá cambiarla al volver a ingresar. Sus sesiones abiertas
        se cerrarán.
      </p>
      <Input.Password
        v-model:value="passwordNueva"
        :maxlength="72"
        placeholder="Mínimo 12 caracteres"
      />
    </Modal>

    <!-- Sucursales, roles y permisos -->
    <Drawer
      :open="pestanaActiva && drawerSucursales"
      @update:open="drawerSucursales = $event"
      :title="`Sucursales y permisos · ${usuarioSel?.nombreUsuario ?? ''}`"
      width="760"
    >
      <Card title="Asignaciones por sucursal" size="small" class="mb-4">
        <Table
          size="small"
          row-key="idSucursal"
          :pagination="false"
          :data-source="asignaciones"
          :columns="[
            { key: 'sucursal', title: 'Sucursal' },
            { key: 'rol', title: 'Rol' },
            { key: 'estado', title: 'Estado' },
            { key: 'acciones', title: 'Acciones' },
          ]"
        >
          <template #bodyCell="{ column, record }">
            <template v-if="column.key === 'sucursal'">
              {{ record.nombreSucursal }}
              <Tag v-if="record.operativa" color="blue">Operativa</Tag>
            </template>
            <template v-else-if="column.key === 'rol'">
              <Select
                v-if="puedeAdministrar && puedeRoles"
                size="small"
                style="width: 160px"
                :value="record.idRol"
                @change="
                  (v) => cambiarRol(record as api.AsignacionSucursal, Number(v))
                "
              >
                <SelectOption
                  v-for="r in roles"
                  :key="r.idRol"
                  :value="r.idRol"
                >
                  {{ r.nombre }}
                </SelectOption>
              </Select>
              <span v-else>{{ record.nombreRol }}</span>
            </template>
            <template v-else-if="column.key === 'estado'">
              <Tag :color="record.activa ? 'green' : 'default'">
                {{ record.activa ? 'Activa' : 'Inactiva' }}
              </Tag>
            </template>
            <template v-else-if="column.key === 'acciones'">
              <Space wrap>
                <Button size="small" @click="verPermisos(record.idSucursal)">
Permisos
</Button>
                <Button
                  v-if="puedeSucursales && !record.operativa"
                  size="small"
                  @click="operativa(record as api.AsignacionSucursal)"
                >
                  Hacer operativa
                </Button>
                <Popconfirm
                  v-if="puedeSucursales"
                  title="¿Quitar la sucursal a este usuario?"
                  ok-text="Quitar"
                  cancel-text="Cancelar"
                  @confirm="quitar(record as api.AsignacionSucursal)"
                >
                  <Button size="small" danger>Quitar</Button>
                </Popconfirm>
              </Space>
            </template>
          </template>
        </Table>

        <Space v-if="puedeSucursales" class="mt-3" wrap>
          <Select
            v-model:value="nuevaAsignacion.idSucursal"
            placeholder="Sucursal"
            style="width: 200px"
          >
            <SelectOption
              v-for="s in sucursales"
              :key="s.idSucursal"
              :value="s.idSucursal"
            >
              {{ s.nombre }}
            </SelectOption>
          </Select>
          <Select
            v-model:value="nuevaAsignacion.idRol"
            placeholder="Rol"
            style="width: 180px"
          >
            <SelectOption v-for="r in roles" :key="r.idRol" :value="r.idRol">
              {{ r.nombre }}
            </SelectOption>
          </Select>
          <Button type="primary" @click="agregarAsignacion">Asignar</Button>
        </Space>
      </Card>

      <Card
        v-if="sucursalDetalle !== null && detallePermisos"
        :title="`Permisos efectivos · ${detallePermisos.nombreRol}`"
        size="small"
      >
        <Table
          size="small"
          row-key="codigo"
          :pagination="false"
          :data-source="detallePermisos.permisos"
          :columns="columnasPermisos"
        >
          <template #bodyCell="{ column, record }">
            <template v-if="column.key === 'estado'">
              <Tag :color="record.efectivo ? 'green' : 'default'">
                {{ record.efectivo ? 'Sí' : 'No' }}
              </Tag>
              <Tooltip :title="`Origen: ${record.origen}`">
                <span class="ml-1 text-xs text-gray-400">{{
                  record.concedidoPorRol ? 'por rol' : 'sin rol'
                }}</span>
              </Tooltip>
            </template>
            <template v-else-if="column.key === 'excepcion'">
              <Select
                v-if="puedeExcepciones"
                size="small"
                style="width: 130px"
                :value="record.excepcion ?? 'HEREDAR'"
                @change="
                  (v) =>
                    cambiarExcepcion(record.codigo, v as api.EfectoExcepcion)
                "
              >
                <SelectOption value="HEREDAR">Heredar</SelectOption>
                <SelectOption value="PERMITIR">Permitir</SelectOption>
                <SelectOption value="DENEGAR">Denegar</SelectOption>
              </Select>
              <span v-else>{{ record.excepcion ?? 'Heredar' }}</span>
            </template>
          </template>
        </Table>
      </Card>
      <Descriptions v-else-if="!detallePermisos" size="small" :column="1">
        <Descriptions.Item label="Permisos">
          Elija una sucursal y pulse «Permisos» para ver y ajustar sus
          excepciones.
        </Descriptions.Item>
      </Descriptions>
    </Drawer>
  </Space>
</template>

<style scoped>
.dato-persona-invalido :deep(input) {
  color: #dc2626;
}
</style>
