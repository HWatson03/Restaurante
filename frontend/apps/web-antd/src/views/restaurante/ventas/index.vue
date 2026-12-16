<script lang="ts" setup>
import type { TableColumnsType } from 'ant-design-vue';

import { computed, onMounted, reactive, ref } from 'vue';

import {
  Alert,
  Button,
  Card,
  Col,
  Input,
  InputNumber,
  message,
  Modal,
  Radio,
  RadioGroup,
  Row,
  Segmented,
  Select,
  SelectOption,
  Space,
  Table,
  Tag,
} from 'ant-design-vue';

import * as api from '#/api/restaurante/catalogo';
import * as ventas from '#/api/restaurante/ventas';
import { useSesionStore } from '#/store/sesion';
import { paginasSiguientes } from '#/utils/paginacion';
import {
  formatearFechaHora,
  formatearMonto,
  intentar,
  requerir,
} from '#/utils/restaurante';

defineOptions({ name: 'Ventas' });

const sesion = useSesionStore();
const puedeCobrar = computed(() => sesion.tiene('ventas.cobrar'));
const puedeDevolver = computed(() => sesion.tiene('ventas.devolver'));
const puedeConsumo = computed(() => sesion.tiene('ventas.cobrar'));

type Seccion = 'consulta' | 'consumo' | 'pos';
const seccion = ref<Seccion>('pos');

const SECCIONES = [
  { label: 'Nueva venta', value: 'pos' },
  { label: 'Consultar / devolver', value: 'consulta' },
  { label: 'Consumo interno', value: 'consumo' },
];

/* ---------- Carta (productos con variantes) ---------- */

const productos = ref<api.Producto[]>([]);
const cargandoCarta = ref(false);
const TIPOS_VENDIBLES = new Set(['COMBO', 'EXTRA', 'PLATO', 'PRODUCTO']);

async function todosLosProductos(): Promise<api.Producto[]> {
  const todos: api.Producto[] = [];
  const primera = await api.listarProductos({
    idSucursal: requerir(sesion.idSucursal),
    pagina: 0,
    tamano: 100,
  });
  if (!primera) return todos;
  todos.push(...primera.contenido);
  for (const pagina of paginasSiguientes(primera.pagina, primera.totalPaginas)) {
    const res = await api.listarProductos({
      idSucursal: requerir(sesion.idSucursal),
      pagina,
      tamano: 100,
    });
    if (!res) break;
    todos.push(...res.contenido);
    if (res.ultima) break;
  }
  return todos;
}

async function cargarCarta() {
  if (sesion.idSucursal === null) return;
  cargandoCarta.value = true;
  const todos = await intentar(() => todosLosProductos());
  productos.value = (todos ?? []).filter(
    (p) =>
      p.activo && !p.archivado && !p.agotado && TIPOS_VENDIBLES.has(p.tipo),
  );
  cargandoCarta.value = false;
}

/* ---------- Pedido en curso ---------- */

interface Item {
  cantidad: number;
  idProducto: number;
  idVariante: number;
  nombre: string;
  precio: number;
}

const canal = ref<ventas.CanalVenta>('SALON');
const carrito = ref<Item[]>([]);
const pedido = ref<null | ventas.Pedido>(null);
const guardandoPedido = ref(false);

function precioVariante(variante: api.Variante) {
  return canal.value === 'SALON'
    ? variante.precioSalon
    : variante.precioDelivery;
}

function agregar(producto: api.Producto, variante: api.Variante) {
  const precio = precioVariante(variante);
  if (precio === null || precio === undefined) {
    message.warning(
      `«${producto.nombre} · ${variante.nombre}» no tiene precio para ${canal.value === 'SALON' ? 'salón' : 'delivery'}.`,
    );
    return;
  }
  const existente = carrito.value.find(
    (i) => i.idVariante === variante.idVarianteProducto,
  );
  if (existente) {
    existente.cantidad += 1;
  } else {
    carrito.value.push({
      cantidad: 1,
      idProducto: producto.idProducto,
      idVariante: variante.idVarianteProducto,
      nombre: `${producto.nombre} · ${variante.nombre}`,
      precio,
    });
  }
  pedido.value = null; // el pedido debe reflejar el carrito antes de cobrar
}

function quitar(item: Item) {
  carrito.value = carrito.value.filter((i) => i !== item);
  pedido.value = null;
}

const total = computed(() =>
  carrito.value.reduce((suma, i) => suma + i.cantidad * i.precio, 0),
);

async function guardarPedido() {
  if (carrito.value.length === 0 || sesion.idSucursal === null) return;
  guardandoPedido.value = true;
  const lineas = carrito.value.map((i) => ({
    cantidad: i.cantidad,
    idProducto: i.idProducto,
    idVarianteProducto: i.idVariante,
  }));
  const res = await intentar(() =>
    pedido.value
      ? ventas.editarPedido(
          requerir(sesion.idSucursal),
          pedido.value.idPedido,
          lineas,
        )
      : ventas.crearPedido(requerir(sesion.idSucursal), canal.value, lineas),
  );
  guardandoPedido.value = false;
  if (res) {
    pedido.value = res;
    message.success(`Pedido #${res.idPedido} guardado`);
  }
}

function nuevaVenta() {
  carrito.value = [];
  pedido.value = null;
}

/* ---------- Cobro ---------- */

const modalCobro = ref(false);
const pagos = ref<{ metodo: ventas.MetodoPago; monto: number }[]>([]);
const cobrando = ref(false);
const ventaCobrada = ref<null | ventas.Venta>(null);

function abrirCobro() {
  if (!pedido.value) {
    message.warning('Guarde el pedido antes de cobrar.');
    return;
  }
  pagos.value = [
    { metodo: 'EFECTIVO', monto: Number(pedido.value.importeTotal) },
  ];
  modalCobro.value = true;
}

const sumaPagos = computed(() =>
  pagos.value.reduce((s, p) => s + (Number(p.monto) || 0), 0),
);

async function cobrar() {
  if (!pedido.value || sesion.idSucursal === null) return;
  if (Math.abs(sumaPagos.value - Number(pedido.value.importeTotal)) > 0.001) {
    message.warning('La suma de los pagos debe igualar el total del pedido.');
    return;
  }
  cobrando.value = true;
  const res = await intentar(() =>
    ventas.cobrarPedido(
      requerir(sesion.idSucursal),
      requerir(pedido.value).idPedido,
      pagos.value.map((p) => ({
        metodo: p.metodo,
        monto: Number(p.monto),
        qrConfirmado: p.metodo === 'QR' ? true : undefined,
      })),
    ),
  );
  cobrando.value = false;
  if (res) {
    ventaCobrada.value = res;
    modalCobro.value = false;
    message.success(`Venta #${res.numeroOrden} cobrada`);
    nuevaVenta();
  }
}

/* ---------- Consulta y devolución ---------- */

const idVentaBuscada = ref<number | undefined>(undefined);
const ventaConsultada = ref<null | ventas.Venta>(null);
const devolucion = reactive({
  motivo: '',
  cantidades: {} as Record<number, null | number>,
  condicion: 'CERRADO' as string,
});
const devolviendo = ref(false);

async function buscarVenta() {
  if (!idVentaBuscada.value || sesion.idSucursal === null) return;
  ventaConsultada.value =
    (await intentar(() =>
      ventas.obtenerVenta(
        requerir(sesion.idSucursal),
        requerir(idVentaBuscada.value),
      ),
    )) ?? null;
  devolucion.cantidades = {};
}

async function devolver() {
  if (!ventaConsultada.value || sesion.idSucursal === null) return;
  const lineas = ventaConsultada.value.lineas
    .map((l) => ({
      cantidad: Number(devolucion.cantidades[l.idVarianteProducto] ?? 0),
      condicion: devolucion.condicion,
      idProducto: l.idProducto,
      idVarianteProducto: l.idVarianteProducto,
    }))
    .filter((l) => l.cantidad > 0);
  if (lineas.length === 0) {
    message.warning('Indique la cantidad a devolver de al menos una línea.');
    return;
  }
  if (!devolucion.motivo.trim()) {
    message.warning('Indique el motivo de la devolución.');
    return;
  }
  devolviendo.value = true;
  const res = await intentar(() =>
    ventas.devolverVenta(
      requerir(sesion.idSucursal),
      requerir(ventaConsultada.value).idVenta,
      {
        lineas,
        motivo: devolucion.motivo.trim(),
      },
    ),
  );
  devolviendo.value = false;
  if (res) {
    message.success(
      `Devolución #${res.idDevolucion} registrada por ${formatearMonto(res.importeTotal)}`,
    );
    devolucion.motivo = '';
    await buscarVenta();
  }
}

const columnasLineas: TableColumnsType<ventas.Linea> = [
  { dataIndex: 'producto', key: 'producto', title: 'Producto' },
  { dataIndex: 'variante', key: 'variante', title: 'Variante' },
  { dataIndex: 'cantidad', key: 'cantidad', title: 'Cantidad', width: 100 },
  { key: 'precio', title: 'Precio', width: 120 },
  { key: 'importe', title: 'Importe', width: 120 },
  { key: 'devolver', title: 'Devolver', width: 140 },
];

/* ---------- Consumo interno ---------- */

const consumo = reactive({
  beneficiario: '',
  cantidad: 1,
  idProducto: undefined as number | undefined,
  idVariante: undefined as number | undefined,
  motivo: '',
  tipo: 'PERSONAL' as ventas.TipoConsumo,
});
const registrandoConsumo = ref(false);

const variantesConsumo = computed(() => {
  const producto = productos.value.find(
    (p) => p.idProducto === consumo.idProducto,
  );
  return producto?.variantes ?? [];
});

async function registrarConsumo() {
  if (
    !consumo.idProducto ||
    !consumo.idVariante ||
    !consumo.motivo.trim() ||
    sesion.idSucursal === null
  ) {
    message.warning('Complete producto, variante y motivo.');
    return;
  }
  registrandoConsumo.value = true;
  const res = await intentar(() =>
    ventas.registrarConsumoInterno(requerir(sesion.idSucursal), {
      beneficiario: consumo.beneficiario.trim() || undefined,
      cantidad: Number(consumo.cantidad),
      idProducto: requerir(consumo.idProducto),
      idVarianteProducto: consumo.idVariante,
      motivo: consumo.motivo.trim(),
      tipo: consumo.tipo,
    }),
  );
  registrandoConsumo.value = false;
  if (res) {
    message.success('Consumo interno registrado');
    consumo.motivo = '';
    consumo.beneficiario = '';
  }
}

onMounted(() => {
  void cargarCarta();
});
</script>

<template>
  <Space direction="vertical" :size="16" style="width: 100%">
    <Segmented v-model:value="seccion" :options="SECCIONES" block />

    <!-- Nueva venta -->
    <Row v-if="seccion === 'pos'" :gutter="16">
      <Col :xs="24" :lg="15">
        <Card title="Carta" :loading="cargandoCarta">
          <Space direction="vertical" :size="12" style="width: 100%">
            <RadioGroup v-model:value="canal" button-style="solid">
              <Radio value="SALON">Salón</Radio>
              <Radio value="DELIVERY">Delivery</Radio>
            </RadioGroup>
            <div v-for="producto in productos" :key="producto.idProducto">
              <div class="mb-1 font-medium">{{ producto.nombre }}</div>
              <Space wrap>
                <Button
                  v-for="variante in producto.variantes.filter(
                    (v) => v.activa && !v.agotado,
                  )"
                  :key="variante.idVarianteProducto"
                  @click="agregar(producto, variante)"
                >
                  {{ variante.nombre }}
                  <span class="ml-1 text-gray-500">
                    {{ formatearMonto(precioVariante(variante)) }}
                  </span>
                </Button>
              </Space>
            </div>
            <span
              v-if="!productos.length && !cargandoCarta"
              class="text-gray-400"
            >
              No hay productos vendibles disponibles.
            </span>
          </Space>
        </Card>
      </Col>

      <Col :xs="24" :lg="9">
        <Card title="Pedido">
          <Space direction="vertical" :size="12" style="width: 100%">
            <Alert
              v-if="pedido"
              type="success"
              show-icon
              :message="`Pedido #${pedido.idPedido} · ${pedido.estado}`"
            />
            <span v-if="!carrito.length" class="text-gray-400">Agregue productos desde la carta.</span>
            <div
              v-for="item in carrito"
              :key="item.idVariante"
              class="flex items-center justify-between gap-2"
            >
              <span class="flex-1">{{ item.nombre }}</span>
              <InputNumber
                v-model:value="item.cantidad"
                :min="1"
                :precision="0"
                style="width: 80px"
                @change="pedido = null"
              />
              <span class="w-24 text-right">{{
                formatearMonto(item.cantidad * item.precio)
              }}</span>
              <Button size="small" danger @click="quitar(item)">✕</Button>
            </div>
            <div
              class="flex justify-between border-t pt-2 text-lg font-semibold"
            >
              <span>Total</span>
              <span>{{
                formatearMonto(pedido ? pedido.importeTotal : total)
              }}</span>
            </div>
            <Space wrap>
              <Button
                v-if="puedeCobrar"
                :disabled="!carrito.length"
                :loading="guardandoPedido"
                @click="guardarPedido"
              >
                {{ pedido ? 'Actualizar pedido' : 'Guardar pedido' }}
              </Button>
              <Button
                v-if="puedeCobrar"
                type="primary"
                :disabled="!pedido"
                @click="abrirCobro"
                >
Cobrar
</Button>
              <Button @click="nuevaVenta">Nueva venta</Button>
            </Space>
            <Alert
              v-if="ventaCobrada"
              type="info"
              show-icon
              :message="`Última venta: #${ventaCobrada.numeroOrden} · ${formatearMonto(ventaCobrada.importeTotal)}`"
            />
          </Space>
        </Card>
      </Col>
    </Row>

    <!-- Consulta y devolución -->
    <Card v-else-if="seccion === 'consulta'" title="Consultar venta">
      <Space>
        <InputNumber
          v-model:value="idVentaBuscada"
          :min="1"
          :precision="0"
          placeholder="ID de venta"
          style="width: 200px"
        />
        <Button type="primary" @click="buscarVenta">Buscar</Button>
      </Space>

      <template v-if="ventaConsultada">
        <div class="mt-4 mb-2">
          Venta <strong>#{{ ventaConsultada.idVenta }}</strong> · Orden
          {{ ventaConsultada.numeroOrden }} ·
          {{ formatearFechaHora(ventaConsultada.fechaCobro) }} · Total
          <strong>{{ formatearMonto(ventaConsultada.importeTotal) }}</strong>
        </div>
        <Table
          :columns="columnasLineas"
          :data-source="ventaConsultada.lineas"
          :pagination="false"
          row-key="idVarianteProducto"
          size="small"
        >
          <template #bodyCell="{ column, record }">
            <template v-if="column.key === 'precio'">
{{
              formatearMonto(record.precioUnitario)
            }}
</template>
            <template v-else-if="column.key === 'importe'">
{{
              formatearMonto(record.importeTotal)
            }}
</template>
            <template v-else-if="column.key === 'devolver'">
              <InputNumber
                v-if="puedeDevolver"
                v-model:value="
                  devolucion.cantidades[record.idVarianteProducto] as
                    | number
                    | undefined
                "
                :min="0"
                :max="Number(record.cantidad)"
                :precision="3"
                size="small"
                style="width: 110px"
              />
            </template>
          </template>
        </Table>

        <Space
          v-if="puedeDevolver"
          class="mt-4"
          direction="vertical"
          style="width: 100%"
        >
          <Select v-model:value="devolucion.condicion" style="width: 260px">
            <SelectOption value="CERRADO">
Producto cerrado (repone stock)
</SelectOption>
            <SelectOption value="ABIERTO">Producto abierto</SelectOption>
            <SelectOption value="PREPARADO">Producto preparado</SelectOption>
          </Select>
          <Input
            v-model:value="devolucion.motivo"
            placeholder="Motivo de la devolución"
            :maxlength="240"
          />
          <Button danger :loading="devolviendo" @click="devolver">
Registrar devolución
</Button>
        </Space>
      </template>
    </Card>

    <!-- Consumo interno -->
    <Card v-else title="Consumo interno (personal, cortesía o insumo)">
      <Row :gutter="[12, 12]">
        <Col :xs="24" :md="8">
          <label>
            Tipo *
            <Select v-model:value="consumo.tipo" style="width: 100%">
              <SelectOption value="PERSONAL">Personal</SelectOption>
              <SelectOption value="CORTESIA">Cortesía</SelectOption>
              <SelectOption value="INSUMO">Insumo</SelectOption>
            </Select>
          </label>
        </Col>
        <Col :xs="24" :md="8">
          <label>
            Producto *
            <Select
              v-model:value="consumo.idProducto"
              style="width: 100%"
              @change="consumo.idVariante = undefined"
            >
              <SelectOption
                v-for="p in productos"
                :key="p.idProducto"
                :value="p.idProducto"
                >{{ p.nombre }}</SelectOption>
            </Select>
          </label>
        </Col>
        <Col :xs="24" :md="8">
          <label>
            Variante *
            <Select
              v-model:value="consumo.idVariante"
              style="width: 100%"
              :disabled="!consumo.idProducto"
            >
              <SelectOption
                v-for="v in variantesConsumo"
                :key="v.idVarianteProducto"
                :value="v.idVarianteProducto"
                >{{ v.nombre }}</SelectOption>
            </Select>
          </label>
        </Col>
        <Col :xs="24" :md="8">
          <label>Cantidad *<InputNumber
              v-model:value="consumo.cantidad"
              :min="0.000001"
              style="width: 100%"
          /></label>
        </Col>
        <Col :xs="24" :md="8">
          <label>Beneficiario<Input
              v-model:value="consumo.beneficiario"
              :maxlength="120"
          /></label>
        </Col>
        <Col :xs="24" :md="8">
          <label>Motivo *<Input v-model:value="consumo.motivo" :maxlength="240" /></label>
        </Col>
      </Row>
      <Tag v-if="!puedeConsumo" color="orange" class="mt-3">
Requiere permiso «ventas.cobrar»
</Tag>
      <Button
        v-if="puedeConsumo"
        class="mt-4"
        type="primary"
        :loading="registrandoConsumo"
        @click="registrarConsumo"
      >
        Registrar consumo
      </Button>
    </Card>

    <!-- Cobro -->
    <Modal
      v-model:open="modalCobro"
      title="Cobrar pedido"
      :confirm-loading="cobrando"
      ok-text="Cobrar"
      cancel-text="Cancelar"
      @ok="cobrar"
    >
      <p class="mb-3">
        Total a cobrar:
        <strong>{{ formatearMonto(pedido?.importeTotal) }}</strong>
      </p>
      <Space v-for="(pago, idx) in pagos" :key="idx" class="mb-2">
        <Select v-model:value="pago.metodo" style="width: 140px">
          <SelectOption value="EFECTIVO">Efectivo</SelectOption>
          <SelectOption value="QR">QR</SelectOption>
        </Select>
        <InputNumber
          v-model:value="pago.monto"
          :min="0.01"
          :precision="2"
          style="width: 160px"
        />
        <Button
          v-if="pagos.length > 1"
          danger
          size="small"
          @click="pagos.splice(idx, 1)"
          >
Quitar
</Button>
      </Space>
      <div class="flex gap-2">
        <Button
          v-if="pagos.length < 2"
          size="small"
          @click="pagos.push({ metodo: 'QR', monto: 0 })"
          >
Agregar pago
</Button>
      </div>
      <p
        class="mt-3"
        :class="
          Math.abs(sumaPagos - Number(pedido?.importeTotal ?? 0)) > 0.001
            ? 'text-red-500'
            : 'text-green-600'
        "
      >
        Pagado: {{ formatearMonto(sumaPagos) }}
      </p>
    </Modal>
  </Space>
</template>
