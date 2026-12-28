<script lang="ts" setup>
import type { TableColumnsType } from 'ant-design-vue';

import { computed, onMounted, reactive, ref } from 'vue';

import {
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
} from 'ant-design-vue';

import * as api from '#/api/restaurante/catalogo';
import { useSesionStore } from '#/store/sesion';
import {
  ejecutar,
  formatearMonto,
  intentar,
  requerir,
} from '#/utils/restaurante';
import { nombreVariante } from '#/utils/venta';

defineOptions({ name: 'CatalogoProductos' });

const sesion = useSesionStore();
const puedeEditar = computed(() => sesion.tiene('menu.editar'));
const puedeAgotar = computed(() => sesion.tiene('menu.agotados.editar'));
const puedePrecios = computed(() => sesion.tiene('menu.precios.editar'));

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

async function cargarAuxiliares() {
  if (sesion.idSucursal === null) return;
  const idSucursal = sesion.idSucursal;
  const [cats, uns] = await Promise.all([
    intentar(() => api.listarCategorias(idSucursal)),
    intentar(() => api.listarUnidades(idSucursal)),
  ]);
  categorias.value = cats ?? [];
  unidades.value = uns ?? [];
}

/* ---------- Listado ---------- */

const cargando = ref(false);
const pagina = ref(0);
const tamano = ref(20);
const listado = ref<api.Producto[]>([]);
const totalElementos = ref(0);

async function cargar() {
  if (sesion.idSucursal === null) return;
  cargando.value = true;
  const res = await intentar(() =>
    api.listarProductos({
      idSucursal: requerir(sesion.idSucursal),
      pagina: pagina.value,
      tamano: tamano.value,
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
const editando = ref<api.Producto | null>(null);
const guardando = ref(false);
const form = reactive({
  descripcion: '',
  idCategoriaMenu: undefined as number | undefined,
  idUnidadBase: undefined as number | undefined,
  nombre: '',
  permiteDevolucion: false,
  permiteReposicion: false,
  precioDelivery: null as null | number,
  precioSalon: null as null | number,
  tipo: 'PLATO' as api.TipoProducto,
});

function abrir(producto?: api.Producto) {
  editando.value = producto ?? null;
  Object.assign(form, {
    descripcion: producto?.descripcion ?? '',
    idCategoriaMenu: producto?.idCategoriaMenu ?? undefined,
    idUnidadBase: producto?.idUnidadBase ?? undefined,
    nombre: producto?.nombre ?? '',
    permiteDevolucion: producto?.permiteDevolucion ?? false,
    permiteReposicion: producto?.permiteReposicion ?? false,
    precioDelivery: null,
    precioSalon: null,
    tipo: producto?.tipo ?? 'PLATO',
  });
  modal.value = true;
}

async function guardar() {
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
          idCategoriaMenu: form.idCategoriaMenu,
          idUnidadBase: form.idUnidadBase,
          nombre: form.nombre.trim(),
          permiteDevolucion: form.permiteDevolucion,
          permiteReposicion: form.permiteReposicion,
        })
      : api.crearProducto({
          descripcion: form.descripcion.trim() || undefined,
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
  if (res) {
    message.success('Producto guardado');
    modal.value = false;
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
const tamano = ref('');
const preciosPendientes = reactive<Record<string, null | number>>({});
const guardandoPrecio = ref(false);
const nombreCompleto = computed(() => nombreVariante(nuevaVariante.value, tamano.value));

function abrirVariantes(producto: api.Producto) {
  nuevaVariante.value = '';
  tamano.value = '';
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
        pageSize: tamano,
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
      v-model:open="modal"
      :title="editando ? 'Editar producto' : 'Nuevo producto'"
      :confirm-loading="guardando"
      ok-text="Guardar"
      cancel-text="Cancelar"
      width="640px"
      @ok="guardar"
    >
      <Space direction="vertical" :size="12" style="width: 100%">
        <label>Nombre *<Input v-model:value="form.nombre" :maxlength="160" /></label>
        <label>
          Tipo *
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
        <label>
          Categoría
          <Select
            v-model:value="form.idCategoriaMenu"
            allow-clear
            style="width: 100%"
            placeholder="Sin categoría"
          >
            <SelectOption
              v-for="c in categorias"
              :key="c.idCategoriaMenu"
              :value="c.idCategoriaMenu"
              >{{ c.nombre }}</SelectOption>
          </Select>
        </label>
        <label>
          Unidad base (inventario)
          <Select
            v-model:value="form.idUnidadBase"
            allow-clear
            style="width: 100%"
            placeholder="No controla inventario"
          >
            <SelectOption
              v-for="u in unidades"
              :key="u.idUnidadMedida"
              :value="u.idUnidadMedida"
              >{{ u.nombre }} ({{ u.simbolo }})</SelectOption>
          </Select>
        </label>
        <label>Descripción<Input v-model:value="form.descripcion" :maxlength="600" /></label>
        <Checkbox v-model:checked="form.permiteDevolucion">
Permite devolución
</Checkbox>
        <Checkbox v-model:checked="form.permiteReposicion">
Permite reposición
</Checkbox>
        <template v-if="!editando && form.tipo !== 'INSUMO'">
          <Space wrap>
            <label>
              Precio salón (Bs)
              <InputNumber
                :value="form.precioSalon ?? undefined"
                :min="0"
                @change="(v) => (form.precioSalon = aNumero(v))"
                :precision="2"
                style="width: 150px"
              />
            </label>
            <label>
              Precio delivery (Bs, opcional)
              <InputNumber
                :value="form.precioDelivery ?? undefined"
                :min="0"
                @change="(v) => (form.precioDelivery = aNumero(v))"
                :precision="2"
                :disabled="form.precioSalon === null"
                style="width: 170px"
              />
            </label>
          </Space>
          <span>
            Sin receta: el plato se vende con su precio pero no descuenta insumos.
            Puede cargar la receta después en Recetas.
          </span>
        </template>
      </Space>
    </Modal>

    <!-- Variantes y precios -->
    <Drawer
      v-model:open="drawer"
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
              <Input v-model:value="tamano" placeholder="Ej. Grande" :maxlength="96" />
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
