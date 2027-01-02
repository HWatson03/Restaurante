<script lang="ts" setup>
import type { TableColumnsType } from 'ant-design-vue';

import { computed, onMounted, reactive, ref, watch } from 'vue';

import { IconifyIcon } from '@vben/icons';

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
import EncabezadoOperacion from '#/components/encabezado-operacion.vue';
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

function normalizar(texto: string) {
  return texto
    .normalize('NFD')
    .replaceAll(/[\u0300-\u036f]/g, '')
    .toLocaleLowerCase('es')
    .trim();
}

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
const busquedaUsuario = ref('');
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

const usuariosVisibles = computed(() => {
  const termino = normalizar(busquedaUsuario.value);
  if (!termino) return listado.value.contenido;
  return listado.value.contenido.filter((u) =>
    normalizar(
      `${u.nombreUsuario} ${u.nombreCompleto} ${u.persona?.ci ?? ''}`,
    ).includes(termino),
  );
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
  { dataIndex: 'nombreUsuario', key: 'nombreUsuario', title: 'Usuario', width: 160 },
  { dataIndex: 'nombreCompleto', key: 'nombreCompleto', title: 'Nombre' },
  {
    key: 'ci',
    title: 'CI',
    width: 130,
    customRender: ({ record }) => record.persona?.ci ?? '—',
  },
  {
    dataIndex: 'activo',
    key: 'activo',
    title: 'Estado',
    width: 100,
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
  if (puedeSucursales.value)
    sucursales.value = (await intentar(api.listarSucursales)) ?? [];
  if (puedeRoles.value) roles.value = (await intentar(api.listarRoles)) ?? [];
  modalAlta.value = true;
}

function cerrarAlta() {
  if (guardando.value) return;
  modalAlta.value = false;
}

async function guardarAlta() {
  if (guardando.value) return;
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
const guardandoPassword = ref(false);
const usuarioPassword = ref<api.UsuarioRespuesta | null>(null);
const passwordNueva = ref('');

function abrirPassword(usuario: api.UsuarioRespuesta) {
  usuarioPassword.value = usuario;
  passwordNueva.value = '';
  modalPassword.value = true;
}

function cerrarPassword() {
  if (guardandoPassword.value) return;
  modalPassword.value = false;
}

async function guardarPassword() {
  if (!usuarioPassword.value || guardandoPassword.value) return;
  if (passwordNueva.value.length < 12) {
    message.warning(
      'La contraseña temporal debe tener al menos 12 caracteres.',
    );
    return;
  }
  guardandoPassword.value = true;
  const ok = await ejecutar(() =>
    api.restablecerPasswordUsuario(
      requerir(usuarioPassword.value).idUsuario,
      passwordNueva.value,
    ),
  );
  guardandoPassword.value = false;
  if (ok) {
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
const cargandoPermisos = ref(false);
const busquedaExcepcion = ref('');
const moduloExcepcion = ref<string>('todos');

const modulosExcepcion = computed(() => {
  const lista = detallePermisos.value?.permisos ?? [];
  const unicos = [...new Set(lista.map((p) => p.modulo))].sort((a, b) =>
    a.localeCompare(b, 'es'),
  );
  return [
    { label: 'Todos los módulos', value: 'todos' },
    ...unicos.map((m) => ({ label: m, value: m })),
  ];
});

const permisosFiltrados = computed(() => {
  const lista = detallePermisos.value?.permisos ?? [];
  const termino = normalizar(busquedaExcepcion.value);
  return lista.filter((p) => {
    if (moduloExcepcion.value !== 'todos' && p.modulo !== moduloExcepcion.value)
      return false;
    if (!termino) return true;
    return normalizar(`${p.modulo} ${p.descripcion} ${p.codigo}`).includes(
      termino,
    );
  });
});

async function abrirSucursales(usuario: api.UsuarioRespuesta) {
  usuarioSel.value = usuario;
  detallePermisos.value = null;
  sucursalDetalle.value = null;
  busquedaExcepcion.value = '';
  moduloExcepcion.value = 'todos';
  drawerSucursales.value = true;

  if (puedeSucursales.value) {
    sucursales.value =
      (await intentar(api.listarSucursales)) ?? sucursales.value;
  }
  if (puedeRoles.value) {
    roles.value = (await intentar(api.listarRoles)) ?? roles.value;
  }

  if (puedeSucursales.value) {
    await recargarAsignaciones();
    const inicial =
      asignaciones.value.find((a) => a.operativa)?.idSucursal ??
      asignaciones.value[0]?.idSucursal ??
      sesion.idSucursal;
    if (inicial !== null && inicial !== undefined) {
      await verPermisos(inicial);
    }
  } else if (sesion.idSucursal !== null) {
    asignaciones.value = [];
    await verPermisos(sesion.idSucursal);
  }
}

async function recargarAsignaciones() {
  if (!usuarioSel.value || !puedeSucursales.value) return;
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
  const sucursalAsignada = nuevaAsignacion.idSucursal;
  if (
    await ejecutar(() =>
      api.agregarSucursalUsuario(
        requerir(usuarioSel.value).idUsuario,
        sucursalAsignada,
        requerir(nuevaAsignacion.idRol),
      ),
    )
  ) {
    message.success('Sucursal asignada');
    nuevaAsignacion.idSucursal = undefined;
    nuevaAsignacion.idRol = undefined;
    await recargarAsignaciones();
    if (sucursalDetalle.value === null) {
      await verPermisos(sucursalAsignada);
    }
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
    if (sucursalDetalle.value === asignacion.idSucursal) {
      await verPermisos(asignacion.idSucursal);
    }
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
    if (sucursalDetalle.value === asignacion.idSucursal) {
      sucursalDetalle.value = null;
      detallePermisos.value = null;
    }
    await recargarAsignaciones();
  }
}

async function verPermisos(idSucursal: number) {
  if (!usuarioSel.value) return;
  sucursalDetalle.value = idSucursal;
  cargandoPermisos.value = true;
  detallePermisos.value =
    (await intentar(() =>
      api.permisosUsuarioEnSucursal(
        requerir(usuarioSel.value).idUsuario,
        idSucursal,
      ),
    )) ?? null;
  cargandoPermisos.value = false;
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
    message.success('Excepción actualizada');
    await verPermisos(requerir(sucursalDetalle.value));
  }
}

const columnasPermisos: TableColumnsType<api.PermisoEfectivo> = [
  { dataIndex: 'modulo', key: 'modulo', title: 'Módulo', width: 120 },
  { dataIndex: 'descripcion', key: 'descripcion', title: 'Permiso' },
  { key: 'estado', title: 'Efectivo', width: 140 },
  { key: 'excepcion', title: 'Excepción', width: 150 },
];

onMounted(() => {
  void cargarUsuarios();
});
</script>

<template>
  <Space direction="vertical" :size="16" style="width: 100%">
    <EncabezadoOperacion
      titulo="Usuarios"
      icono="lucide:users"
      detalle="Administra cuentas, roles por sucursal y excepciones de permiso."
    />

    <Card title="Cuentas de usuario">
      <template #extra>
        <Space wrap>
          <Input
            v-model:value="busquedaUsuario"
            allow-clear
            placeholder="Buscar usuario, nombre o CI…"
            aria-label="Buscar usuario"
            style="width: 220px"
          >
            <template #prefix>
              <IconifyIcon icon="lucide:search" class="text-muted-foreground" aria-hidden="true" />
            </template>
          </Input>
          <span>Solo activos</span>
          <Switch v-model:checked="soloActivos" />
          <Button v-if="puedeAdministrar" type="primary" @click="abrirAlta">
            Nuevo usuario
          </Button>
        </Space>
      </template>

      <Table
        :columns="columnas"
        :data-source="usuariosVisibles"
        :loading="cargando"
        :scroll="{ x: 760 }"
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
      :closable="false"
      :mask-closable="false"
      :keyboard="!guardando"
      wrap-class-name="modal-admin-usuarios"
      width="min(680px, calc(100vw - 32px))"
      centered
      @cancel="cerrarAlta"
    >
      <template #title>
        <div class="flex items-start justify-between gap-4">
          <div class="min-w-0">
            <h2 class="text-base font-semibold">Nuevo usuario</h2>
            <p class="mt-1 text-sm font-normal text-muted-foreground">
              Crea la cuenta y asigna su sucursal y rol inicial.
            </p>
          </div>
          <button
            type="button"
            class="cerrar-modal-admin"
            aria-label="Cerrar"
            title="Cerrar (Esc)"
            :disabled="guardando"
            @click="cerrarAlta"
          >
            <IconifyIcon icon="lucide:x" class="size-5" aria-hidden="true" />
          </button>
        </div>
      </template>

      <Alert
        type="info"
        show-icon
        class="mb-4"
        message="Se crea una persona nueva. El usuario deberá cambiar la contraseña temporal en su primer ingreso."
      />
      <form id="formulario-alta-usuario" @submit.prevent="guardarAlta">
        <fieldset :disabled="guardando" class="grid grid-cols-1 gap-3 sm:grid-cols-2">
          <label class="grid gap-1 text-sm"><span>Usuario *</span><Input
              v-model:value="formAlta.nombreUsuario"
              :maxlength="80"
          /></label>
          <label class="grid gap-1 text-sm"><span>CI *</span><Input v-model:value="formAlta.ci" :maxlength="30" :status="errorVisibleAlta('ci') ? 'error' : undefined" :class="{ 'dato-persona-invalido': errorVisibleAlta('ci') }" @blur="marcarTocadoAlta('ci')" @input="marcarTocadoAlta('ci')" /><span v-if="errorVisibleAlta('ci')" class="text-xs text-red-600">{{ errorVisibleAlta('ci') }}</span></label>
          <label class="grid gap-1 text-sm"><span>Nombres *</span><Input v-model:value="formAlta.nombres" :maxlength="120" :status="errorVisibleAlta('nombres') ? 'error' : undefined" :class="{ 'dato-persona-invalido': errorVisibleAlta('nombres') }" @blur="marcarTocadoAlta('nombres')" @input="marcarTocadoAlta('nombres')" /><span v-if="errorVisibleAlta('nombres')" class="text-xs text-red-600">{{ errorVisibleAlta('nombres') }}</span></label>
          <label class="grid gap-1 text-sm"><span>Apellido paterno</span><Input
              v-model:value="formAlta.paterno"
              :maxlength="80"
              :status="errorVisibleAlta('paterno') ? 'error' : undefined"
              :class="{ 'dato-persona-invalido': errorVisibleAlta('paterno') }"
              @blur="marcarTocadoAlta('paterno')"
              @input="marcarTocadoAlta('paterno')"
          /><span v-if="errorVisibleAlta('paterno')" class="text-xs text-red-600">{{ errorVisibleAlta('paterno') }}</span></label>
          <label class="grid gap-1 text-sm"><span>Apellido materno</span><Input
              v-model:value="formAlta.materno"
              :maxlength="80"
              :status="errorVisibleAlta('materno') ? 'error' : undefined"
              :class="{ 'dato-persona-invalido': errorVisibleAlta('materno') }"
              @blur="marcarTocadoAlta('materno')"
              @input="marcarTocadoAlta('materno')"
          /><span v-if="errorVisibleAlta('materno')" class="text-xs text-red-600">{{ errorVisibleAlta('materno') }}</span></label>
          <label class="grid gap-1 text-sm"><span>Teléfono</span><Input v-model:value="formAlta.telefono" :maxlength="40" :status="errorVisibleAlta('telefono') ? 'error' : undefined" :class="{ 'dato-persona-invalido': errorVisibleAlta('telefono') }" @blur="marcarTocadoAlta('telefono')" @input="marcarTocadoAlta('telefono')" /><span v-if="errorVisibleAlta('telefono')" class="text-xs text-red-600">{{ errorVisibleAlta('telefono') }}</span></label>
          <label class="grid gap-1 text-sm"><span>Correo</span><Input v-model:value="formAlta.email" :maxlength="160" :status="errorVisibleAlta('email') ? 'error' : undefined" :class="{ 'dato-persona-invalido': errorVisibleAlta('email') }" @blur="marcarTocadoAlta('email')" @input="marcarTocadoAlta('email')" /><span v-if="errorVisibleAlta('email')" class="text-xs text-red-600">{{ errorVisibleAlta('email') }}</span></label>
          <label class="grid gap-1 text-sm">
            <span>Contraseña temporal *</span>
            <Input.Password
              v-model:value="formAlta.passwordTemporal"
              :maxlength="72"
            />
          </label>
          <label class="grid gap-1 text-sm">
            <span>Sucursal *</span>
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
          <label class="grid gap-1 text-sm">
            <span>Rol *</span>
            <Select v-model:value="formAlta.idRol" placeholder="Rol">
              <SelectOption v-for="r in roles" :key="r.idRol" :value="r.idRol">
                {{ r.nombre }}
              </SelectOption>
            </Select>
          </label>
        </fieldset>
      </form>

      <template #footer>
        <div class="flex flex-wrap items-center justify-between gap-3">
          <span class="text-xs text-muted-foreground">La contraseña temporal requiere mínimo 12 caracteres.</span>
          <Button type="primary" html-type="submit" form="formulario-alta-usuario" :loading="guardando">
            Crear usuario
          </Button>
        </div>
      </template>
    </Modal>

    <!-- Contraseña temporal -->
    <Modal
      :open="pestanaActiva && modalPassword"
      :closable="false"
      :mask-closable="false"
      :keyboard="!guardandoPassword"
      wrap-class-name="modal-admin-usuarios"
      width="min(520px, calc(100vw - 32px))"
      centered
      @cancel="cerrarPassword"
    >
      <template #title>
        <div class="flex items-start justify-between gap-4">
          <div class="min-w-0">
            <h2 class="text-base font-semibold">
              Contraseña temporal · {{ usuarioPassword?.nombreUsuario ?? '' }}
            </h2>
            <p class="mt-1 text-sm font-normal text-muted-foreground">
              Sus sesiones abiertas se cerrarán inmediatamente.
            </p>
          </div>
          <button
            type="button"
            class="cerrar-modal-admin"
            aria-label="Cerrar"
            title="Cerrar (Esc)"
            :disabled="guardandoPassword"
            @click="cerrarPassword"
          >
            <IconifyIcon icon="lucide:x" class="size-5" aria-hidden="true" />
          </button>
        </div>
      </template>

      <form id="formulario-password-usuario" class="space-y-3" @submit.prevent="guardarPassword">
        <p class="text-sm text-muted-foreground">
          El usuario deberá cambiarla al volver a ingresar.
        </p>
        <Input.Password
          v-model:value="passwordNueva"
          :disabled="guardandoPassword"
          :maxlength="72"
          placeholder="Mínimo 12 caracteres"
        />
      </form>

      <template #footer>
        <div class="flex justify-end">
          <Button type="primary" html-type="submit" form="formulario-password-usuario" :loading="guardandoPassword">
            Asignar contraseña
          </Button>
        </div>
      </template>
    </Modal>

    <!-- Sucursales, roles y permisos -->
    <Drawer
      :open="pestanaActiva && drawerSucursales"
      :closable="false"
      :mask-closable="false"
      :keyboard="true"
      root-class-name="drawer-admin-usuarios"
      width="min(860px, 100vw)"
      @close="drawerSucursales = false"
    >
      <template #title>
        <div class="flex items-start gap-3">
          <button
            type="button"
            class="cerrar-drawer-admin"
            aria-label="Cerrar"
            title="Cerrar (Esc)"
            @click="drawerSucursales = false"
          >
            <IconifyIcon icon="lucide:x" class="size-5" aria-hidden="true" />
          </button>
          <div class="min-w-0">
            <h2 class="text-base font-semibold">
              Sucursales y permisos · {{ usuarioSel?.nombreUsuario ?? '' }}
            </h2>
            <p class="mt-1 text-sm font-normal text-muted-foreground">
              Ajusta el rol por sucursal o concede/deniega permisos puntuales sin cambiar el rol base.
            </p>
          </div>
        </div>
      </template>

      <Card v-if="puedeSucursales" title="Asignaciones por sucursal" size="small" class="mb-4">
        <Table
          size="small"
          row-key="idSucursal"
          :pagination="false"
          :scroll="{ x: 560 }"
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
                <Button
                  size="small"
                  :type="sucursalDetalle === record.idSucursal ? 'primary' : 'default'"
                  @click="verPermisos(record.idSucursal)"
                >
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

        <Space class="mt-3" wrap>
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
        <div class="mb-3 flex flex-wrap items-center gap-2">
          <Input
            v-model:value="busquedaExcepcion"
            allow-clear
            placeholder="Buscar permiso…"
            aria-label="Buscar permiso efectivo"
            style="width: 220px"
          >
            <template #prefix>
              <IconifyIcon icon="lucide:search" class="text-muted-foreground" aria-hidden="true" />
            </template>
          </Input>
          <Select
            v-model:value="moduloExcepcion"
            :options="modulosExcepcion"
            style="width: 190px"
            aria-label="Filtrar por módulo"
          />
        </div>

        <Table
          size="small"
          row-key="codigo"
          :loading="cargandoPermisos"
          :pagination="false"
          :scroll="{ x: 560 }"
          :data-source="permisosFiltrados"
          :columns="columnasPermisos"
        >
          <template #bodyCell="{ column, record }">
            <template v-if="column.key === 'modulo'">
              <span class="capitalize">{{ record.modulo }}</span>
            </template>
            <template v-else-if="column.key === 'estado'">
              <Tag :color="record.efectivo ? 'green' : 'default'">
                {{ record.efectivo ? 'Sí' : 'No' }}
              </Tag>
              <Tooltip :title="`Origen: ${record.origen}`">
                <span class="ml-1 text-xs text-muted-foreground">{{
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
      <Descriptions v-else-if="!cargandoPermisos" size="small" :column="1">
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
:global(.modal-admin-usuarios .ant-modal-content) { display: flex; flex-direction: column; max-height: calc(100dvh - 32px); padding: 0; overflow: hidden; }
:global(.modal-admin-usuarios .ant-modal-header) { flex-shrink: 0; margin: 0; padding: 18px 24px; border-bottom: 1px solid hsl(var(--border)); background: hsl(var(--accent)); }
:global(.modal-admin-usuarios .ant-modal-body) { min-height: 0; padding: 20px 24px; overflow-y: auto; }
:global(.modal-admin-usuarios .ant-modal-footer) { flex-shrink: 0; margin: 0; padding: 14px 24px; border-top: 1px solid hsl(var(--border)); }
:global(.drawer-admin-usuarios .ant-drawer-header) { padding: 18px 24px; border-bottom: 1px solid hsl(var(--border)); background: hsl(var(--accent)); }
:global(.drawer-admin-usuarios .ant-drawer-header-title), :global(.drawer-admin-usuarios .ant-drawer-title) { width: 100%; }
:global(.drawer-admin-usuarios .ant-drawer-body) { padding: 20px 24px; }
:global(.drawer-admin-usuarios .ant-btn-default:not(:disabled)) { border-color: hsl(var(--primary) / 40%); font-weight: 600; }
:global(.drawer-admin-usuarios .ant-btn-default:not(:disabled):hover) { border-color: hsl(var(--primary)); color: hsl(var(--primary)); background: hsl(var(--primary) / 8%); }
.cerrar-modal-admin, .cerrar-drawer-admin { display: flex; flex-shrink: 0; align-items: center; justify-content: center; width: 36px; height: 36px; border: 1px solid hsl(var(--destructive) / 50%); border-radius: 9px; color: hsl(var(--destructive)); background: hsl(var(--destructive) / 10%); }
.cerrar-modal-admin:hover:not(:disabled), .cerrar-drawer-admin:hover:not(:disabled) { border-color: hsl(var(--destructive)); color: white; background: hsl(var(--destructive)); }
.cerrar-modal-admin:focus-visible, .cerrar-drawer-admin:focus-visible { outline: 2px solid hsl(var(--destructive)); outline-offset: 2px; }
.cerrar-modal-admin:disabled, .cerrar-drawer-admin:disabled { cursor: not-allowed; opacity: .5; }
@media (max-width: 575px) {
  :global(.modal-admin-usuarios .ant-modal-header), :global(.modal-admin-usuarios .ant-modal-body), :global(.modal-admin-usuarios .ant-modal-footer),
  :global(.drawer-admin-usuarios .ant-drawer-header), :global(.drawer-admin-usuarios .ant-drawer-body) { padding: 14px; }
}
</style>
