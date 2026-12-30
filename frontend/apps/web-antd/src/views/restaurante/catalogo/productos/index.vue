<script lang="ts" setup>
import type { TableColumnsType } from 'ant-design-vue';

import { computed, onMounted, reactive, ref, watch } from 'vue';

import { IconifyIcon } from '@vben/icons';

import {
  Alert,
  Button,
  Card,
  Checkbox,
  Drawer,
  Input,
  InputNumber,
  message,
  Modal,
  Popconfirm,
  Select,
  SelectOption,
  Space,
  Switch,
  Table,
  Tag,
  Textarea,
  theme,
} from 'ant-design-vue';

import * as api from '#/api/restaurante/catalogo';
import { useSesionStore } from '#/store/sesion';
import { usePestanaActiva } from '#/utils/pestana-activa';
import {
  ejecutar,
  formatearMonto,
  intentar,
  requerir,
} from '#/utils/restaurante';
import { nombreVariante } from '#/utils/venta';

import EditorReceta from '../EditorReceta.vue';
import SelectorIconoProducto from '../SelectorIconoProducto.vue';

defineOptions({ name: 'CatalogoProductos' });

const pestanaActiva = usePestanaActiva();
watch(pestanaActiva, (activa) => {
  if (activa) void cargar();
});
const { token: tokensAntd } = theme.useToken();

const sesion = useSesionStore();
const puedeEditar = computed(() => sesion.tiene('menu.editar'));
const puedeAgotar = computed(() => sesion.tiene('menu.agotados.editar'));
const puedePrecios = computed(() => sesion.tiene('menu.precios.editar'));
const puedeCrearReceta = computed(() => sesion.tiene('recetas.crear'));
const puedeGestionarReceta = computed(() =>
  sesion.tiene('recetas.consultar') &&
  sesion.tieneAlguno(['recetas.crear', 'recetas.editar']),
);

const TIPOS: { etiqueta: string; valor: api.TipoProducto }[] = [
  { etiqueta: 'Plato', valor: 'PLATO' },
  { etiqueta: 'Producto', valor: 'PRODUCTO' },
  { etiqueta: 'Insumo', valor: 'INSUMO' },
  { etiqueta: 'Extra', valor: 'EXTRA' },
  { etiqueta: 'Combo', valor: 'COMBO' },
];

/* ---------- Catálogos auxiliares ---------- */

const categorias = ref<api.Categoria[]>([]);
const unidades = ref<api.Unidad[]>([]);
const cargandoAuxiliares = ref(false);

async function cargarAuxiliares() {
  if (sesion.idSucursal === null) return;
  const idSucursal = sesion.idSucursal;
  cargandoAuxiliares.value = true;
  const [cats, uns] = await Promise.all([
    intentar(() => api.listarCategorias(idSucursal)),
    intentar(() => api.listarUnidades(idSucursal)),
  ]);
  if (idSucursal === sesion.idSucursal) {
    categorias.value = cats ?? [];
    unidades.value = uns ?? [];
  }
  cargandoAuxiliares.value = false;
}

/* ---------- Listado ---------- */

const cargando = ref(false);
const pagina = ref(0);
const tamanoPagina = ref(20);
const listado = ref<api.Producto[]>([]);
const totalElementos = ref(0);

async function cargar() {
  if (sesion.idSucursal === null) return;
  cargando.value = true;
  const res = await intentar(() =>
    api.listarProductos({
      idSucursal: requerir(sesion.idSucursal),
      pagina: pagina.value,
      tamano: tamanoPagina.value,
    }),
  );
  if (res) {
    listado.value = res.contenido;
    totalElementos.value = res.totalElementos;
  }
  cargando.value = false;
}

const columnas: TableColumnsType<api.Producto> = [
  { dataIndex: 'nombre', key: 'nombre', title: 'Producto' },
  { dataIndex: 'tipo', key: 'tipo', title: 'Tipo', width: 110 },
  { key: 'precios', title: 'Precios (salón / delivery)' },
  { key: 'estado', title: 'Estado', width: 200 },
  { key: 'acciones', title: 'Acciones', width: 300 },
];

/* ---------- Alta / edición ---------- */

const modal = ref(false);
const modalCategoria = ref(false);
const guardandoCategoria = ref(false);
const confirmarDescarte = ref(false);
const confirmarDescarteCategoria = ref(false);
const formCategoria = reactive({ descripcion: '', nombre: '' });
const editando = ref<api.Producto | null>(null);
const guardando = ref(false);
const productoConRecetaPendiente = ref<api.Producto>();
const editorReceta = ref<{ nueva: boolean; producto: api.Producto }>();
const objetivosReceta = computed(() => {
  const producto = editorReceta.value?.producto;
  if (!producto) return [];
  if (producto.variantes.length === 0) {
    return [{ idVariante: null, nombre: producto.nombre }];
  }
  return producto.variantes.filter((v) => v.activa).map((v) => ({
    idVariante: v.idVarianteProducto,
    nombre: `${producto.nombre} · ${v.nombre}`,
  }));
});
const form = reactive({
  descripcion: '',
  icono: null as null | string,
  idCategoriaMenu: undefined as number | undefined,
  idUnidadBase: undefined as number | undefined,
  nombre: '',
  permiteDevolucion: false,
  permiteReposicion: false,
  precioDelivery: null as null | number,
  precioSalon: null as null | number,
  tipo: 'PLATO' as api.TipoProducto,
});
let formularioInicial = '';

function abrir(producto?: api.Producto) {
  editando.value = producto ?? null;
  Object.assign(form, {
    descripcion: producto?.descripcion ?? '',
    icono: producto?.icono ?? null,
    idCategoriaMenu: producto?.idCategoriaMenu ?? undefined,
    idUnidadBase: producto?.idUnidadBase ?? undefined,
    nombre: producto?.nombre ?? '',
    permiteDevolucion: producto?.permiteDevolucion ?? false,
    permiteReposicion: producto?.permiteReposicion ?? false,
    precioDelivery: null,
    precioSalon: null,
    tipo: producto?.tipo ?? 'PLATO',
  });
  formularioInicial = JSON.stringify(form);
  confirmarDescarte.value = false;
  modal.value = true;
}

function solicitarCierreProducto() {
  if (guardando.value || modalCategoria.value) return;
  if (JSON.stringify(form) === formularioInicial) {
    cerrarModalProducto();
  } else {
    confirmarDescarte.value = true;
  }
}

function cerrarModalProducto() {
  confirmarDescarte.value = false;
  modal.value = false;
}

function abrirCategoria() {
  Object.assign(formCategoria, { descripcion: '', nombre: '' });
  confirmarDescarteCategoria.value = false;
  modalCategoria.value = true;
}

function solicitarCierreCategoria() {
  if (guardandoCategoria.value) return;
  if (formCategoria.nombre.trim() || formCategoria.descripcion.trim()) {
    confirmarDescarteCategoria.value = true;
  } else {
    cerrarModalCategoria();
  }
}

function cerrarModalCategoria() {
  confirmarDescarteCategoria.value = false;
  modalCategoria.value = false;
}

async function guardarCategoria() {
  const idSucursal = sesion.idSucursal;
  const nombre = formCategoria.nombre.trim();
  if (
    guardandoCategoria.value ||
    confirmarDescarteCategoria.value ||
    !nombre ||
    idSucursal === null ||
    !puedeEditar.value
  ) return;

  guardandoCategoria.value = true;
  const categoria = await intentar(() =>
    api.crearCategoria(idSucursal, {
      descripcion: formCategoria.descripcion.trim() || undefined,
      nombre,
    }),
  );
  guardandoCategoria.value = false;
  if (!categoria || sesion.idSucursal !== idSucursal) return;

  categorias.value = [...categorias.value, categoria].sort((a, b) =>
    a.nombre.localeCompare(b.nombre, 'es'),
  );
  form.idCategoriaMenu = categoria.idCategoriaMenu;
  cerrarModalCategoria();
}

function continuarConReceta() {
  const producto = productoConRecetaPendiente.value;
  productoConRecetaPendiente.value = undefined;
  if (producto && sesion.idSucursal === producto.idSucursal && puedeCrearReceta.value) {
    editorReceta.value = { nueva: true, producto };
  }
}

async function guardar(crearReceta = false) {
  if (guardando.value) return;
  if (!form.nombre.trim() || sesion.idSucursal === null) {
    message.warning('El nombre es obligatorio.');
    return;
  }
  guardando.value = true;
  const idSucursal = sesion.idSucursal;
  const res = await intentar(() =>
    editando.value
      ? api.editarProducto(requerir(editando.value).idProducto, idSucursal, {
          descripcion: form.descripcion.trim() || undefined,
          icono: form.icono,
          idCategoriaMenu: form.idCategoriaMenu,
          idUnidadBase: form.idUnidadBase,
          nombre: form.nombre.trim(),
          permiteDevolucion: form.permiteDevolucion,
          permiteReposicion: form.permiteReposicion,
        })
      : api.crearProducto({
          descripcion: form.descripcion.trim() || undefined,
          icono: form.icono,
          idCategoriaMenu: form.idCategoriaMenu,
          idSucursal,
          idUnidadBase: form.idUnidadBase,
          nombre: form.nombre.trim(),
          permiteDevolucion: form.permiteDevolucion,
          permiteReposicion: form.permiteReposicion,
          precioDelivery: form.precioDelivery ?? undefined,
          precioSalon: form.precioSalon ?? undefined,
          tipo: form.tipo,
        }),
  );
  guardando.value = false;
  if (res && sesion.idSucursal === idSucursal) {
    message.success('Producto guardado');
    if (crearReceta && res.tipo === 'PLATO' && puedeCrearReceta.value) {
      productoConRecetaPendiente.value = res;
    }
    cerrarModalProducto();
    await cargar();
  }
}

async function cambiarActivo(producto: api.Producto, activo: boolean) {
  if (sesion.idSucursal === null) return;
  if (
    await ejecutar(() =>
      api.cambiarActivoProducto(
        producto.idProducto,
        requerir(sesion.idSucursal),
        activo,
      ),
    )
  ) {
    message.success(activo ? 'Producto activado' : 'Producto desactivado');
    await cargar();
  }
}

async function cambiarAgotado(producto: api.Producto, agotado: boolean) {
  if (sesion.idSucursal === null) return;
  if (
    await ejecutar(() =>
      api.cambiarAgotadoProducto(
        producto.idProducto,
        requerir(sesion.idSucursal),
        agotado,
      ),
    )
  ) {
    message.success(agotado ? 'Marcado como agotado' : 'Disponible de nuevo');
    await cargar();
  }
}

async function archivar(producto: api.Producto) {
  if (sesion.idSucursal === null) return;
  if (
    await ejecutar(() =>
      api.eliminarProducto(producto.idProducto, requerir(sesion.idSucursal)),
    )
  ) {
    message.success('Producto archivado');
    await cargar();
  }
}

/* ---------- Variantes y precios ---------- */

const drawer = ref(false);
const productoVariantes = ref<api.Producto | null>(null);
const canalesPrecio: api.CanalPrecio[] = ['SALON', 'DELIVERY'];
const nuevaVariante = ref('');
const tamanoVariante = ref('');
const preciosPendientes = reactive<Record<string, null | number>>({});
const guardandoPrecio = ref(false);
const nombreCompleto = computed(() =>
  nombreVariante(nuevaVariante.value, tamanoVariante.value),
);

function abrirVariantes(producto: api.Producto) {
  nuevaVariante.value = '';
  tamanoVariante.value = '';
  for (const clave of Object.keys(preciosPendientes)) delete preciosPendientes[clave];
  productoVariantes.value = producto;
  drawer.value = true;
}

async function recargarProducto() {
  if (!productoVariantes.value || sesion.idSucursal === null) return;
  const actualizado = await intentar(() =>
    api.obtenerProducto(
      requerir(productoVariantes.value).idProducto,
      requerir(sesion.idSucursal),
    ),
  );
  if (actualizado) {
    productoVariantes.value = actualizado;
    await cargar();
  }
}

async function agregarVariante() {
  if (
    !productoVariantes.value ||
    sesion.idSucursal === null ||
    !nuevaVariante.value.trim()
  )
    return;
  const res = await intentar(() =>
    api.crearVariante(
      requerir(productoVariantes.value).idProducto,
      requerir(sesion.idSucursal),
      nombreCompleto.value,
    ),
  );
  if (res) {
    nuevaVariante.value = '';
    message.success('Variante creada');
    await recargarProducto();
  }
}

async function quitarVariante(variante: api.Variante) {
  if (!productoVariantes.value || sesion.idSucursal === null) return;
  if (
    await ejecutar(() =>
      api.eliminarVariante(
        requerir(productoVariantes.value).idProducto,
        variante.idVarianteProducto,
        requerir(sesion.idSucursal),
      ),
    )
  ) {
    message.success('Variante archivada');
    await recargarProducto();
  }
}

/** Convierte el valor de un `InputNumber` (vacío → null). */
function aNumero(valor: unknown): null | number {
  return valor === null || valor === undefined || valor === ''
    ? null
    : Number(valor);
}

async function fijarPrecio(variante: api.Variante, canal: api.CanalPrecio) {
  const clave = variante.idVarianteProducto + canal;
  const importe = preciosPendientes[clave];
  const producto = productoVariantes.value;
  const sucursal = sesion.idSucursal;
  if (!producto || sucursal === null || importe == null || guardandoPrecio.value) return;
  guardandoPrecio.value = true;
  try {
    const ok = await ejecutar(() => api.fijarPrecio(
      producto.idProducto, variante.idVarianteProducto, sucursal, canal, importe,
    ));
    if (ok && sucursal === sesion.idSucursal && producto === productoVariantes.value) {
      delete preciosPendientes[clave];
      message.success('Precio actualizado');
      await recargarProducto();
    }
  } finally {
    guardandoPrecio.value = false;
  }
}

async function cambiarAgotadoVariante(
  variante: api.Variante,
  agotado: boolean,
) {
  if (!productoVariantes.value || sesion.idSucursal === null) return;
  if (
    await ejecutar(() =>
      api.cambiarAgotadoVariante(
        requerir(productoVariantes.value).idProducto,
        variante.idVarianteProducto,
        requerir(sesion.idSucursal),
        agotado,
      ),
    )
  ) {
    message.success(agotado ? 'Variante agotada' : 'Variante disponible');
    await recargarProducto();
  }
}

onMounted(() => {
  void cargarAuxiliares();
  void cargar();
});
</script>

<template>
  <Card title="Productos y menú">
    <template #extra>
      <Button v-if="puedeEditar" type="primary" @click="abrir()">
Nuevo producto
</Button>
    </template>

    <Table
      :columns="columnas"
      :data-source="listado"
      :loading="cargando"
      :pagination="{
        current: pagina + 1,
        pageSize: tamanoPagina,
        total: totalElementos,
        showSizeChanger: false,
        onChange: (p: number) => {
          pagina = p - 1;
          cargar();
        },
      }"
      row-key="idProducto"
      size="middle"
    >
      <template #bodyCell="{ column, record }">
        <template v-if="column.key === 'tipo'">
          {{
            TIPOS.find((t) => t.valor === record.tipo)?.etiqueta ?? record.tipo
          }}
        </template>
        <template v-else-if="column.key === 'precios'">
          <div v-for="v in record.variantes" :key="v.idVarianteProducto">
            <span class="font-medium">{{ v.nombre }}:</span>
            {{ formatearMonto(v.precioSalon) }} /
            {{ formatearMonto(v.precioDelivery) }}
          </div>
          <span v-if="!record.variantes.length" class="text-gray-400">Sin variantes</span>
        </template>
        <template v-else-if="column.key === 'estado'">
          <Space wrap>
            <Tag :color="record.activo ? 'green' : 'default'">
{{
              record.activo ? 'Activo' : 'Inactivo'
            }}
</Tag>
            <Tag v-if="record.agotado" color="red">Agotado</Tag>
          </Space>
        </template>
        <template v-else-if="column.key === 'acciones'">
          <Space wrap>
            <Button size="small" @click="abrirVariantes(record as api.Producto)">
Variantes y precios
</Button>
            <Button
              v-if="puedeEditar"
              size="small"
              @click="abrir(record as api.Producto)"
              >
Editar
</Button>
            <Button
              v-if="
                puedeGestionarReceta &&
                record.tipo === 'PLATO' &&
                record.activo &&
                !record.archivado &&
                (!record.variantes.length || record.variantes.some((v: api.Variante) => v.activa))
              "
              size="small"
              @click="editorReceta = { nueva: false, producto: record as api.Producto }"
            >
              Receta
            </Button>
            <Switch
              v-if="puedeEditar"
              size="small"
              :checked="record.activo"
              checked-children="Activo"
              un-checked-children="Inactivo"
              @change="(v) => cambiarActivo(record as api.Producto, Boolean(v))"
            />
            <Button
              v-if="puedeAgotar"
              size="small"
              :danger="!record.agotado"
              @click="cambiarAgotado(record as api.Producto, !record.agotado)"
            >
              {{ record.agotado ? 'Reponer' : 'Marcar agotado' }}
            </Button>
            <Popconfirm
              v-if="puedeEditar"
              title="¿Archivar este producto?"
              ok-text="Archivar"
              cancel-text="Cancelar"
              @confirm="archivar(record as api.Producto)"
            >
              <Button size="small" danger>Archivar</Button>
            </Popconfirm>
          </Space>
        </template>
      </template>
    </Table>

    <!-- Alta / edición -->
    <Modal
      :open="pestanaActiva && modal"
      :after-close="continuarConReceta"
      :closable="false"
      :keyboard="!guardando && !modalCategoria"
      :mask-closable="false"
      width="1080px"
      wrap-class-name="modal-edicion-catalogo modal-producto"
      centered
      @update:open="solicitarCierreProducto"
    >
      <template #title>
        <div class="flex min-h-8 items-center justify-between gap-4">
          <span class="text-base font-semibold">
            {{ editando ? 'Editar producto' : 'Nuevo producto' }}
          </span>
          <button
            type="button"
            aria-label="Cerrar"
            title="Cerrar"
            :disabled="guardando || modalCategoria"
            class="cerrar-modal-catalogo cerrar-modal-producto"
            @click="solicitarCierreProducto"
          >
            <IconifyIcon aria-hidden="true" class="size-5" icon="lucide:x" />
          </button>
        </div>
      </template>

      <div class="producto-secciones">
        <section aria-labelledby="producto-datos-titulo" class="producto-tarjeta producto-datos">
          <h3 id="producto-datos-titulo" class="producto-tarjeta-titulo">Datos del producto</h3>
          <div class="grid gap-x-5 gap-y-3 sm:grid-cols-2">
            <label class="grid gap-1.5 sm:col-span-2">
              <span>Nombre *</span>
              <Input v-model:value="form.nombre" :maxlength="160" />
            </label>
            <label class="grid min-w-0 content-start gap-1.5">
              <span>Tipo *</span>
              <Select
                v-model:value="form.tipo"
                :disabled="!!editando"
                style="width: 100%"
              >
                <SelectOption v-for="t in TIPOS" :key="t.valor" :value="t.valor">{{
                  t.etiqueta
                }}</SelectOption>
              </Select>
            </label>
            <div class="grid min-w-0 content-start gap-1.5">
              <div class="flex flex-wrap items-center justify-between gap-x-2">
                <label for="producto-categoria">Categoría</label>
                <Button
                  v-if="puedeEditar"
                  class="!border-primary/40 !bg-primary/10 !text-primary"
                  :disabled="guardando || cargandoAuxiliares"
                  @click="abrirCategoria"
                >
                  <template #icon>
                    <IconifyIcon icon="lucide:plus" class="size-4" aria-hidden="true" />
                  </template>
                  Nueva categoría
                </Button>
              </div>
              <Select
                id="producto-categoria"
                v-model:value="form.idCategoriaMenu"
                aria-describedby="producto-categoria-ayuda"
                allow-clear
                style="width: 100%"
                placeholder="Sin categoría"
              >
                <SelectOption
                  v-for="c in categorias"
                  :key="c.idCategoriaMenu"
                  :value="c.idCategoriaMenu"
                >
                  {{ c.nombre }}
                </SelectOption>
              </Select>
              <p id="producto-categoria-ayuda" class="text-xs text-muted-foreground">
                Agrupa productos en el menú, por ejemplo, Bebidas, Platos principales o Postres.
              </p>
            </div>
            <label class="grid gap-1.5 sm:col-span-2">
              <span>Descripción del producto (opcional)</span>
              <Textarea
                v-model:value="form.descripcion"
                aria-describedby="producto-descripcion-ayuda"
                :maxlength="600"
                :rows="3"
              />
              <span id="producto-descripcion-ayuda" class="text-xs text-muted-foreground">
                Describe este producto. Ej.: pollo frito con papas y ensalada.
              </span>
            </label>
          </div>
        </section>
        <section aria-label="Icono del producto" class="producto-tarjeta producto-icono">
          <SelectorIconoProducto
            v-if="modal"
            v-model="form.icono"
            compacto
            id-panel="producto-iconos-opciones"
            :disabled="guardando || confirmarDescarte"
          />
        </section>
        <section aria-labelledby="producto-stock-titulo" class="producto-tarjeta producto-stock">
          <h3 id="producto-stock-titulo" class="producto-tarjeta-titulo">Inventario y devoluciones</h3>
          <div class="grid gap-4">
            <label class="grid min-w-0 gap-1.5">
              <span>Cómo se cuenta el stock</span>
              <Select
                v-model:value="form.idUnidadBase"
                allow-clear
                style="width: 100%"
                placeholder="Elegir cómo se cuenta"
              >
                <SelectOption
                  v-for="u in unidades"
                  :key="u.idUnidadMedida"
                  :value="u.idUnidadMedida"
                  >{{ u.nombre }} ({{ u.simbolo }})</SelectOption>
              </Select>
              <span class="text-xs text-muted-foreground">
                Ejemplos: pollo entero por unidad, harina por kilo o aceite por
                litro. Los insumos requieren una medida.
              </span>
            </label>
            <div class="flex flex-wrap gap-x-5 gap-y-2">
              <Checkbox v-model:checked="form.permiteDevolucion">
                Permite devolución
              </Checkbox>
              <Checkbox v-model:checked="form.permiteReposicion">
                Permite reposición
              </Checkbox>
            </div>
          </div>
        </section>
        <section
          v-if="!editando && form.tipo !== 'INSUMO'"
          aria-labelledby="producto-precios-titulo"
          class="producto-tarjeta producto-precios"
        >
          <h3 id="producto-precios-titulo" class="producto-tarjeta-titulo">Precios</h3>
          <div class="grid gap-3 sm:grid-cols-2">
            <label class="grid min-w-0 gap-1.5">
              <span>Precio salón (Bs)</span>
              <InputNumber
                :value="form.precioSalon ?? undefined"
                :min="0"
                :precision="2"
                style="width: 100%"
                @change="(v) => (form.precioSalon = aNumero(v))"
              />
            </label>
            <label class="grid min-w-0 gap-1.5">
              <span>Precio delivery (Bs, opcional)</span>
              <InputNumber
                :value="form.precioDelivery ?? undefined"
                :min="0"
                :precision="2"
                :disabled="form.precioSalon === null"
                style="width: 100%"
                @change="(v) => (form.precioDelivery = aNumero(v))"
              />
            </label>
            <Alert
              v-if="form.tipo === 'PLATO'"
              class="sm:col-span-2"
              type="info"
              show-icon
              message="Un plato sin receta se puede vender, pero la venta no descuenta sus insumos."
            />
          </div>
        </section>
      </div>
      <template #footer>
        <div v-if="confirmarDescarte" class="space-y-3">
          <Alert
            type="warning"
            show-icon
            message="¿Descartar los cambios sin guardar?"
          />
          <div class="flex flex-wrap justify-end gap-2">
            <Button @click="confirmarDescarte = false">Seguir editando</Button>
            <Button danger @click="cerrarModalProducto">Descartar cambios</Button>
          </div>
        </div>
        <div v-else class="flex flex-wrap justify-end gap-2">
          <Button
            :type="!editando && form.tipo === 'PLATO' && puedeCrearReceta ? 'default' : 'primary'"
            :loading="guardando"
            @click="guardar()"
          >
            Guardar
          </Button>
          <Button
            v-if="!editando && form.tipo === 'PLATO' && puedeCrearReceta"
            type="primary"
            :loading="guardando"
            @click="guardar(true)"
          >
            Guardar y crear receta
          </Button>
        </div>
      </template>
    </Modal>

    <Modal
      :open="pestanaActiva && modal && modalCategoria"
      :closable="false"
      :keyboard="!guardandoCategoria"
      :mask-closable="false"
      :z-index="tokensAntd.zIndexPopupBase + 1"
      wrap-class-name="modal-edicion-catalogo modal-categoria"
      centered
      @update:open="solicitarCierreCategoria"
    >
      <template #title>
        <div class="flex min-h-8 items-center justify-between gap-4">
          <span class="text-base font-semibold">Nueva categoría</span>
          <button
            type="button"
            aria-label="Cerrar"
            title="Cerrar"
            :disabled="guardandoCategoria"
            class="cerrar-modal-catalogo cerrar-modal-categoria"
            @click="solicitarCierreCategoria"
          >
            <IconifyIcon aria-hidden="true" class="size-5" icon="lucide:x" />
          </button>
        </div>
      </template>

      <section aria-labelledby="categoria-datos-titulo" class="producto-tarjeta producto-datos">
        <h3 id="categoria-datos-titulo" class="producto-tarjeta-titulo">Datos de la categoría</h3>
        <div class="grid gap-4">
          <p class="text-sm text-muted-foreground">
            Una categoría agrupa productos en el menú, por ejemplo, Bebidas,
            Platos principales o Postres.
          </p>
          <label class="grid gap-1.5">
            <span>Nombre de la categoría *</span>
            <Input
              v-model:value="formCategoria.nombre"
              :maxlength="100"
              :disabled="guardandoCategoria"
              @press-enter="guardarCategoria"
            />
          </label>
          <label class="grid gap-1.5">
            <span>Descripción de la categoría (opcional)</span>
            <Textarea
              v-model:value="formCategoria.descripcion"
              aria-describedby="categoria-descripcion-ayuda"
              :maxlength="240"
              :disabled="guardandoCategoria"
              :rows="2"
            />
            <span id="categoria-descripcion-ayuda" class="text-xs text-muted-foreground">
              Describe qué productos reúne esta categoría. Ej.: hamburguesas,
              pollo frito y acompañamientos.
            </span>
          </label>
        </div>
      </section>
      <template #footer>
        <div v-if="confirmarDescarteCategoria" class="space-y-3">
          <Alert
            type="warning"
            show-icon
            message="¿Descartar los cambios sin guardar?"
          />
          <div class="flex flex-wrap justify-end gap-2">
            <Button @click="confirmarDescarteCategoria = false">
              Seguir editando
            </Button>
            <Button danger @click="cerrarModalCategoria">Descartar cambios</Button>
          </div>
        </div>
        <Button
          v-else
          type="primary"
          :disabled="!formCategoria.nombre.trim()"
          :loading="guardandoCategoria"
          @click="guardarCategoria"
        >
          Crear categoría
        </Button>
      </template>
    </Modal>

    <EditorReceta
      v-if="editorReceta && editorReceta.producto.idSucursal === sesion.idSucursal"
      :open="pestanaActiva"
      :id-producto="editorReceta.producto.idProducto"
      :id-sucursal="editorReceta.producto.idSucursal"
      :nombre="editorReceta.producto.nombre"
      :nueva="editorReceta.nueva"
      :objetivos="objetivosReceta"
      @cerrar="editorReceta = undefined"
      @guardada="editorReceta = undefined"
    />

    <!-- Variantes y precios -->
    <Drawer
      :open="pestanaActiva && drawer"
      @update:open="drawer = $event"
      :title="`Variantes · ${productoVariantes?.nombre ?? ''}`"
      width="640"
    >
      <Space direction="vertical" :size="16" style="width: 100%">
        <div v-if="puedeEditar" class="space-y-3">
          <p>Crea una variante por combinación y asigna sus precios abajo.</p>
          <div class="grid gap-3 sm:grid-cols-2">
            <label>Presa o variante
              <Input v-model:value="nuevaVariante" placeholder="Ej. Pecho" :maxlength="100" />
            </label>
            <label>Tamaño opcional
              <Input v-model:value="tamanoVariante" placeholder="Ej. Grande" :maxlength="96" />
            </label>
          </div>
          <Button type="primary" :disabled="!nuevaVariante.trim() || nombreCompleto.length > 100" @click="agregarVariante">
            Agregar variante
          </Button>
          <span class="ml-2">{{ nombreCompleto }}</span>
          <p v-if="nombreCompleto.length > 100">Usa hasta 100 caracteres en total.</p>
        </div>

        <Card
          v-for="variante in productoVariantes?.variantes ?? []"
          :key="variante.idVarianteProducto"
          size="small"
          :title="variante.nombre"
        >
          <template #extra>
            <Space>
              <Tag v-if="variante.agotado" color="red">Agotada</Tag>
              <Button
                v-if="puedeAgotar"
                size="small"
                @click="cambiarAgotadoVariante(variante, !variante.agotado)"
              >
                {{ variante.agotado ? 'Reponer' : 'Agotar' }}
              </Button>
              <Popconfirm
                v-if="puedeEditar"
                title="¿Archivar esta variante?"
                ok-text="Archivar"
                cancel-text="Cancelar"
                @confirm="quitarVariante(variante)"
              >
                <Button size="small" danger>Archivar</Button>
              </Popconfirm>
            </Space>
          </template>
          <Space wrap>
            <div v-for="canalPrecio in canalesPrecio" :key="canalPrecio">
              <label>
                {{ canalPrecio === 'SALON' ? 'Salón' : 'Delivery' }} (Bs)
                <InputNumber
                  :value="(preciosPendientes[variante.idVarianteProducto + canalPrecio] ?? (canalPrecio === 'SALON' ? variante.precioSalon : variante.precioDelivery)) ?? undefined"
                  :min="0"
                  :precision="2"
                  :disabled="!puedePrecios || guardandoPrecio"
                  style="width: 110px"
                  @change="(v) => preciosPendientes[variante.idVarianteProducto + canalPrecio] = aNumero(v)"
                  @press-enter="fijarPrecio(variante, canalPrecio)"
                />
              </label>
              <Button v-if="puedePrecios" type="link" :disabled="guardandoPrecio || preciosPendientes[variante.idVarianteProducto + canalPrecio] == null" @click="fijarPrecio(variante, canalPrecio)">Guardar</Button>
            </div>
          </Space>
        </Card>
        <span v-if="!productoVariantes?.variantes?.length" class="text-gray-400">Este producto aún no tiene variantes.</span>
      </Space>
    </Drawer>
  </Card>
</template>

<style scoped>
:global(.modal-edicion-catalogo .ant-modal-content) {
  padding: 0;
}

:global(.modal-edicion-catalogo .ant-modal-header) {
  margin: 0;
  padding: 0.75rem 1.5rem;
  border-block-end: 1px solid hsl(var(--border));
  background: hsl(var(--accent));
}

:global(.modal-edicion-catalogo .ant-modal-body) {
  padding: 1.25rem 1.5rem;
}

:global(.modal-edicion-catalogo .ant-modal-footer) {
  margin: 0;
  padding: 0.75rem 1.5rem;
  border-block-start: 1px solid hsl(var(--border));
}

.cerrar-modal-catalogo {
  display: grid;
  width: 2rem;
  height: 2rem;
  flex-shrink: 0;
  place-items: center;
  border: 1px solid hsl(var(--border));
  border-radius: 50%;
  background: hsl(var(--background));
  box-shadow: 0 1px 2px rgb(0 0 0 / 10%);
  color: hsl(var(--foreground));
}

.cerrar-modal-catalogo:hover:not(:disabled) {
  border-color: hsl(var(--foreground));
  background: hsl(var(--accent));
}

.cerrar-modal-catalogo:focus-visible {
  outline: 2px solid hsl(var(--primary));
  outline-offset: 2px;
}

.cerrar-modal-catalogo:disabled {
  cursor: not-allowed;
  opacity: 0.5;
}

:global(.modal-producto .ant-modal-body),
:global(.modal-categoria .ant-modal-body) {
  max-height: calc(100dvh - 12rem);
  overflow-y: auto;
  background: hsl(var(--muted) / 35%);
}

.producto-secciones {
  display: grid;
  grid-template-columns: minmax(0, 3fr) minmax(0, 2fr);
  align-items: start;
  gap: 1rem;
}

.producto-tarjeta {
  min-width: 0;
  padding: 1rem;
  border: 1px solid hsl(var(--border));
  border-radius: 0.75rem;
  background: hsl(var(--background));
}

.producto-tarjeta-titulo {
  margin: -1rem -1rem 1rem;
  padding: 0.75rem 1rem;
  border-block-end: 1px solid hsl(var(--border));
  border-radius: 0.75rem 0.75rem 0 0;
  background: hsl(var(--muted) / 60%);
  font-size: 0.875rem;
  font-weight: 600;
}

.producto-datos .producto-tarjeta-titulo {
  background: hsl(var(--primary) / 8%);
}

.producto-icono {
  border-color: hsl(var(--primary) / 25%);
  background: hsl(var(--primary) / 4%);
}

.cerrar-modal-producto,
.cerrar-modal-categoria {
  border-color: hsl(var(--destructive) / 35%);
  background: hsl(var(--destructive) / 10%);
  color: hsl(var(--destructive));
}

.cerrar-modal-producto:hover:not(:disabled),
.cerrar-modal-categoria:hover:not(:disabled) {
  border-color: hsl(var(--destructive));
  background: hsl(var(--destructive) / 20%);
}

@media (max-width: 767px) {
  .producto-secciones {
    grid-template-columns: minmax(0, 1fr);
  }

  :global(.modal-producto .ant-modal-body),
  :global(.modal-categoria .ant-modal-body) {
    padding: 1rem;
  }
}
</style>
