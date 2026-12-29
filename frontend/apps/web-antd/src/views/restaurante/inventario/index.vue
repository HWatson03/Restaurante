<script lang="ts" setup>
import type { TableColumnsType } from 'ant-design-vue';

import { computed, nextTick, onMounted, reactive, ref, watch } from 'vue';

import {
  Alert,
  Button,
  Card,
  Col,
  Input,
  InputNumber,
  message,
  Modal,
  Popconfirm,
  Row,
  Segmented,
  Select,
  SelectOption,
  Space,
  Table,
  Tag,
} from 'ant-design-vue';

import * as api from '#/api/restaurante/catalogo';
import * as inv from '#/api/restaurante/inventario';
import { useSesionStore } from '#/store/sesion';
import { nuevaClaveIdempotencia } from '#/utils/idempotencia';
import { paginasSiguientes } from '#/utils/paginacion';
import { usePestanaActiva } from '#/utils/pestana-activa';
import {
  ejecutar,
  etiquetaEstado,
  formatearCantidad,
  formatearFechaHora,
  intentar,
  requerir,
} from '#/utils/restaurante';

import Recepciones from './Recepciones.vue';

defineOptions({ name: 'Inventario' });

const pestanaActiva = usePestanaActiva();

const sesion = useSesionStore();
const puedeEntradas = computed(() => sesion.tiene('inventario.entradas'));
const puedeMermas = computed(() => sesion.tiene('inventario.mermas'));
const puedeAjustes = computed(() => sesion.tiene('inventario.ajustes'));
const puedeConteos = computed(() => sesion.tiene('inventario.conteos'));

type Seccion = 'alertas' | 'conteos' | 'recepciones' | 'stock';
const seccion = ref<Seccion>('stock');
const vistaRecepciones = ref<InstanceType<typeof Recepciones>>();

async function abrirRecepcion() {
  seccion.value = 'recepciones';
  await nextTick();
  vistaRecepciones.value?.abrir();
}

/* ---------- Artículos controlados (con unidad base) ---------- */

const articulos = ref<api.Producto[]>([]);
const idProducto = ref<number | undefined>(undefined);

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

async function cargarArticulos() {
  if (sesion.idSucursal === null) return;
  const todos = await intentar(() => todosLosProductos());
  articulos.value = (todos ?? []).filter(
    (p) =>
      (p.tipo === 'INSUMO' || p.tipo === 'PRODUCTO') &&
      p.idUnidadBase !== null &&
      !p.archivado,
  );
}

const articuloSel = computed(() =>
  articulos.value.find((a) => a.idProducto === idProducto.value),
);

/* ---------- Saldo y movimientos ---------- */

const saldo = ref<inv.Saldo | null>(null);
const movimientos = ref<inv.Movimiento[]>([]);
const cargandoStock = ref(false);

async function cargarStock() {
  if (sesion.idSucursal === null || idProducto.value === undefined) {
    saldo.value = null;
    movimientos.value = [];
    return;
  }
  cargandoStock.value = true;
  const [s, m] = await Promise.all([
    intentar(() =>
      inv.obtenerSaldo(requerir(sesion.idSucursal), requerir(idProducto.value)),
    ),
    intentar(() =>
      inv.listarMovimientos(
        requerir(sesion.idSucursal),
        requerir(idProducto.value),
      ),
    ),
  ]);
  saldo.value = s ?? null;
  movimientos.value = m ?? [];
  cargandoStock.value = false;
}

watch(idProducto, () => void cargarStock());

const columnasMovimientos: TableColumnsType<inv.Movimiento> = [
  { key: 'fecha', title: 'Fecha', width: 170 },
  { dataIndex: 'tipo', key: 'tipo', title: 'Tipo', width: 160 },
  { key: 'cantidad', title: 'Cantidad', width: 120 },
  { dataIndex: 'referencia', key: 'referencia', title: 'Referencia' },
  { dataIndex: 'motivo', key: 'motivo', title: 'Motivo' },
  { key: 'acciones', title: '', width: 110 },
];

/* ---------- Operaciones ---------- */

type Operacion = 'ajuste' | 'entrada' | 'merma' | 'stockMinimo';
const operacion = ref<null | Operacion>(null);
const guardando = ref(false);
const form = reactive({
  cantidad: 0 as number,
  codigoLote: '',
  fechaVencimiento: '' as string,
  incrementar: true,
  motivo: '',
  referencia: '',
});

const TITULO_OPERACION: Record<Operacion, string> = {
  ajuste: 'Ajuste de inventario',
  entrada: 'Entrada de inventario',
  merma: 'Registrar merma',
  stockMinimo: 'Stock mínimo',
};

function abrirOperacion(tipo: Operacion) {
  operacion.value = tipo;
  Object.assign(form, {
    cantidad:
      tipo === 'stockMinimo' ? Number(saldo.value?.saldoFisico ?? 0) : 0,
    codigoLote: '',
    fechaVencimiento: '',
    incrementar: true,
    motivo: '',
    referencia: '',
  });
}

async function guardarOperacion() {
  if (
    sesion.idSucursal === null ||
    idProducto.value === undefined ||
    !operacion.value
  )
    return;
  const idS = sesion.idSucursal;
  const idP = idProducto.value;
  const cantidad = Number(form.cantidad);
  if (operacion.value !== 'stockMinimo' && !(cantidad > 0)) {
    message.warning('La cantidad debe ser mayor que cero.');
    return;
  }
  guardando.value = true;
  let ok: boolean;
  if (operacion.value === 'entrada') {
    ok =
      (await intentar(() =>
        inv.registrarEntrada(idS, idP, {
          cantidad,
          codigoLoteExterno: form.codigoLote.trim() || undefined,
          fechaVencimiento: form.fechaVencimiento || undefined,
          referencia: form.referencia.trim() || undefined,
        }),
      )) !== undefined;
  } else if (operacion.value === 'merma') {
    if (!form.motivo.trim() || !form.referencia.trim()) {
      message.warning('Indique referencia y motivo.');
      guardando.value = false;
      return;
    }
    ok =
      (await intentar(() =>
        inv.registrarMerma(idS, idP, {
          cantidad,
          motivo: form.motivo.trim(),
          referencia: form.referencia.trim(),
        }),
      )) !== undefined;
  } else if (operacion.value === 'ajuste') {
    if (!form.motivo.trim() || !form.referencia.trim()) {
      message.warning('Indique referencia y motivo.');
      guardando.value = false;
      return;
    }
    ok =
      (await intentar(() =>
        inv.registrarAjuste(idS, idP, {
          cantidad,
          incrementar: form.incrementar,
          motivo: form.motivo.trim(),
          referencia: form.referencia.trim(),
        }),
      )) !== undefined;
  } else {
    ok =
      (await intentar(() =>
        inv.fijarStockMinimo(idS, idP, Number(form.cantidad)),
      )) !== undefined;
  }
  guardando.value = false;
  if (ok) {
    message.success('Operación registrada');
    operacion.value = null;
    await cargarStock();
    await cargarAlertas();
  }
}

async function revertir(movimiento: inv.Movimiento) {
  if (sesion.idSucursal === null) return;
  const motivo = `Reversión del movimiento #${movimiento.idMovimientoInventario}`;
  if (
    await ejecutar(() =>
      inv.revertirMovimiento(
        requerir(sesion.idSucursal),
        movimiento.idMovimientoInventario,
        motivo,
      ),
    )
  ) {
    message.success('Movimiento revertido');
    await cargarStock();
  }
}

/* ---------- Alertas ---------- */

const alertas = ref<inv.Alerta[]>([]);

async function cargarAlertas() {
  if (sesion.idSucursal === null) return;
  alertas.value =
    (await intentar(() => inv.listarAlertas(requerir(sesion.idSucursal)))) ??
    [];
}

const columnasAlertas: TableColumnsType<inv.Alerta> = [
  { dataIndex: 'nombreProducto', key: 'nombreProducto', title: 'Producto' },
  { key: 'tipo', title: 'Alerta', width: 160 },
  { dataIndex: 'mensaje', key: 'mensaje', title: 'Detalle' },
  { key: 'vence', title: 'Vencimiento', width: 130 },
];

/* ---------- Conteo físico ---------- */

const conteo = ref<inv.Conteo | null>(null);
const idsConteo = ref<number[]>([]);
const motivoConteo = ref('');
const cantidadesContadas = reactive<Partial<Record<number, null | number>>>({});
const accionConteo = ref<'cancelar' | 'confirmar' | 'iniciar' | null>(null);
let intentoConteo: undefined | { clave: string; contenido: string };

const filasConteo = computed<inv.DetalleConteo[]>(() =>
  conteo.value?.detalles ?? idsConteo.value.map((idProducto) => ({
    cantidadContada: null,
    cantidadSistema: null,
    diferencia: null,
    idProducto,
  })),
);

const conteoCompleto = computed(() => !!conteo.value && filasConteo.value.every((fila) => {
  const cantidad = cantidadesContadas[fila.idProducto];
  return typeof cantidad === 'number' && Number.isFinite(cantidad) && cantidad >= 0;
}));

function idInputConteo(idProducto: number) {
  return `cantidad-conteo-${idProducto}`;
}

function registrarCantidad(idProducto: number, cantidad: null | number | string) {
  cantidadesContadas[idProducto] = cantidad === null || cantidad === '' ? null : Number(cantidad);
}

function limpiarFormularioConteo() {
  idsConteo.value = [];
  motivoConteo.value = '';
}

async function iniciarConteo() {
  const sucursal = sesion.idSucursal;
  const motivo = motivoConteo.value.trim();
  if (
    accionConteo.value || !puedeConteos.value || conteo.value || sucursal === null ||
    idsConteo.value.length === 0 ||
    !motivo
  ) return;

  const idProductos = [...idsConteo.value].sort((a, b) => a - b);
  const contenido = JSON.stringify([sucursal, idProductos, motivo]);
  if (intentoConteo?.contenido !== contenido) {
    intentoConteo = { clave: nuevaClaveIdempotencia(), contenido };
  }
  const clave = intentoConteo.clave;
  accionConteo.value = 'iniciar';
  const res = await intentar(() =>
    inv.iniciarConteo(sucursal, { idProductos, motivo }, clave),
  );
  accionConteo.value = null;
  if (!res || sesion.idSucursal !== sucursal) return;
  conteo.value = res;
  for (const detalle of res.detalles) {
    cantidadesContadas[detalle.idProducto] = detalle.cantidadContada;
  }
  const primera = res.detalles[0];
  if (primera) {
    await nextTick();
    document.getElementById(idInputConteo(primera.idProducto))?.focus();
  }
}

async function confirmarConteo() {
  const actual = conteo.value;
  const sucursal = sesion.idSucursal;
  if (!actual || sucursal === null || !puedeConteos.value || accionConteo.value || !conteoCompleto.value) return;
  accionConteo.value = 'confirmar';
  try {
    for (const detalle of actual.detalles) {
      const cantidad = requerir(cantidadesContadas[detalle.idProducto]);
      if (detalle.cantidadContada != null && Number(detalle.cantidadContada) === cantidad) continue;
      const guardado = await intentar(() =>
        inv.contarArticulo(sucursal, actual.idConteoInventario, detalle.idProducto, cantidad),
      );
      if (!guardado || sesion.idSucursal !== sucursal) return;
      conteo.value = guardado;
    }
    const res = await intentar(() => inv.confirmarConteo(sucursal, actual.idConteoInventario));
    if (!res || sesion.idSucursal !== sucursal) return;
    message.success('Conteo confirmado; el inventario fue ajustado');
    intentoConteo = undefined;
    conteo.value = null;
    idsConteo.value = [];
    await cargarStock();
    await cargarAlertas();
  } finally {
    accionConteo.value = null;
  }
}

async function cancelarConteo() {
  const actual = conteo.value;
  const sucursal = sesion.idSucursal;
  if (!actual || sucursal === null || !puedeConteos.value || accionConteo.value) return;
  accionConteo.value = 'cancelar';
  const res = await intentar(() =>
    inv.cancelarConteo(sucursal, actual.idConteoInventario),
  );
  accionConteo.value = null;
  if (res && sesion.idSucursal === sucursal) {
    message.info('Conteo cancelado');
    intentoConteo = undefined;
    conteo.value = null;
    limpiarFormularioConteo();
  }
}

const columnasConteo = computed<TableColumnsType<inv.DetalleConteo>>(() => [
  { key: 'producto', title: 'Artículo' },
  ...(conteo.value ? [{ key: 'sistema', title: 'En sistema', width: 110 }] : []),
  { key: 'contada', title: 'Cantidad contada', width: 160 },
]);

function nombreArticulo(idP: number) {
  return articulos.value.find((a) => a.idProducto === idP)?.nombre ?? `#${idP}`;
}

onMounted(() => {
  void cargarArticulos();
  void cargarAlertas();
});
</script>

<template>
  <Space direction="vertical" :size="16" style="width: 100%">
    <Segmented
      v-model:value="seccion"
      block
      :options="[
        { label: 'Stock y movimientos', value: 'stock' },
        { label: 'Recepciones', value: 'recepciones' },
        { label: 'Alertas', value: 'alertas' },
        { label: 'Conteo físico', value: 'conteos' },
      ]"
    />

    <Recepciones
      v-if="seccion === 'recepciones'"
      ref="vistaRecepciones"
      :activa="pestanaActiva"
      :articulos="articulos"
      @guardada="cargarStock"
    />

    <Card v-if="seccion === 'stock'" title="Stock por artículo">
      <template v-if="puedeEntradas" #extra>
        <Button type="primary" @click="abrirRecepcion">Recibir insumos</Button>
      </template>
      <Select
        v-model:value="idProducto"
        show-search
        option-filter-prop="label"
        placeholder="Seleccione un insumo o producto"
        style="width: 100%; max-width: 420px"
        :options="
          articulos.map((a) => ({ label: a.nombre, value: a.idProducto }))
        "
      />

      <template v-if="articuloSel">
        <Row :gutter="12" class="mt-4">
          <Col
            v-for="item in [
              { etiqueta: 'Físico', valor: saldo?.saldoFisico },
              { etiqueta: 'Reservado', valor: saldo?.reservado },
              { etiqueta: 'Disponible', valor: saldo?.disponible },
              { etiqueta: 'Vencido', valor: saldo?.vencido },
            ]"
            :key="item.etiqueta"
            :xs="12"
            :md="6"
          >
            <Card size="small">
              <div class="text-gray-500">{{ item.etiqueta }}</div>
              <div class="text-2xl font-semibold">
                {{ formatearCantidad(item.valor) }}
              </div>
            </Card>
          </Col>
        </Row>

        <Space wrap class="mt-4">
          <Button
            v-if="puedeEntradas"
            type="primary"
            @click="abrirOperacion('entrada')"
            >
Entrada
</Button>
          <Button v-if="puedeMermas" @click="abrirOperacion('merma')">
Merma
</Button>
          <Button v-if="puedeAjustes" @click="abrirOperacion('ajuste')">
Ajuste
</Button>
          <Button v-if="puedeAjustes" @click="abrirOperacion('stockMinimo')">
Stock mínimo
</Button>
        </Space>

        <Table
          class="mt-4"
          :columns="columnasMovimientos"
          :data-source="movimientos"
          :loading="cargandoStock"
          :pagination="{ pageSize: 15, showSizeChanger: false }"
          row-key="idMovimientoInventario"
          size="small"
        >
          <template #bodyCell="{ column, record }">
            <template v-if="column.key === 'fecha'">
{{
              formatearFechaHora(record.fechaMovimiento)
            }}
</template>
            <template v-else-if="column.key === 'tipo'">
{{
              etiquetaEstado(record.tipo)
            }}
</template>
            <template v-else-if="column.key === 'cantidad'">
{{
              formatearCantidad(record.cantidad)
            }}
</template>
            <template v-else-if="column.key === 'acciones' && puedeAjustes">
              <Popconfirm
                title="¿Revertir este movimiento?"
                ok-text="Revertir"
                cancel-text="Cancelar"
                @confirm="revertir(record as inv.Movimiento)"
              >
                <Button size="small" danger>Revertir</Button>
              </Popconfirm>
            </template>
          </template>
        </Table>
      </template>
    </Card>

    <Card v-else-if="seccion === 'alertas'" title="Alertas de inventario">
      <Table
        :columns="columnasAlertas"
        :data-source="alertas"
        :pagination="false"
        row-key="idProducto"
        size="middle"
      >
        <template #bodyCell="{ column, record }">
          <template v-if="column.key === 'tipo'">
            <Tag :color="record.tipo.includes('VENC') ? 'red' : 'orange'">
{{
              record.tipo
            }}
</Tag>
          </template>
          <template v-else-if="column.key === 'vence'">
{{
            record.fechaVencimiento ?? '—'
          }}
</template>
        </template>
      </Table>
      <span v-if="!alertas.length" class="text-gray-400">Sin alertas activas.</span>
    </Card>

    <Card v-else-if="seccion === 'conteos'" class="max-w-4xl" title="Conteo físico">
      <template v-if="puedeConteos" #extra>
        <Button
          v-if="conteo"
          danger
          :disabled="accionConteo === 'confirmar'"
          :loading="accionConteo === 'cancelar'"
          @click="cancelarConteo"
        >
          Cancelar conteo
        </Button>
        <Button
          v-else-if="idsConteo.length || motivoConteo"
          :disabled="accionConteo !== null"
          @click="limpiarFormularioConteo"
        >
          Limpiar formulario
        </Button>
      </template>
      <Alert
        v-if="!puedeConteos"
        type="info"
        show-icon
        message="Necesita permiso para realizar conteos."
      />

      <div v-else class="space-y-4">
        <div v-if="!conteo" class="grid items-end gap-3 sm:grid-cols-2 lg:grid-cols-[minmax(0,1fr)_minmax(0,1fr)_auto]">
          <label class="grid min-w-0 gap-1.5">
            <span>Artículos a contar</span>
            <Select
              v-model:value="idsConteo"
              mode="multiple"
              show-search
              option-filter-prop="label"
              :max-tag-count="2"
              :disabled="accionConteo !== null"
              placeholder="Buscar artículos"
              :options="articulos.map((a) => ({ label: a.nombre, value: a.idProducto }))"
            />
          </label>
          <label class="grid gap-1.5">
            <span>Motivo</span>
            <Input v-model:value="motivoConteo" :disabled="accionConteo !== null" :maxlength="240" />
          </label>
          <Button
            class="justify-self-start"
            type="primary"
            :disabled="!idsConteo.length || !motivoConteo.trim()"
            :loading="accionConteo === 'iniciar'"
            @click="iniciarConteo"
          >
            Iniciar conteo
          </Button>
        </div>
        <div v-else class="flex flex-wrap items-center gap-2 text-sm">
          <strong>Conteo #{{ conteo.idConteoInventario }}</strong>
          <Tag>{{ etiquetaEstado(conteo.estado) }}</Tag>
        </div>

        <template v-if="filasConteo.length">
          <Table
            :columns="columnasConteo"
            :data-source="filasConteo"
            :pagination="false"
            :scroll="{ x: 360 }"
            row-key="idProducto"
            size="small"
          >
            <template #bodyCell="{ column, record }">
              <template v-if="column.key === 'producto'">
                {{ nombreArticulo(record.idProducto) }}
              </template>
              <template v-else-if="column.key === 'sistema'">
                {{ formatearCantidad(record.cantidadSistema) }}
              </template>
              <template v-else-if="column.key === 'contada'">
                <InputNumber
                  :id="idInputConteo(record.idProducto)"
                  :value="conteo ? cantidadesContadas[record.idProducto] : undefined"
                  :aria-label="`Cantidad contada de ${nombreArticulo(record.idProducto)}`"
                  :disabled="!conteo || accionConteo !== null"
                  :min="0"
                  :precision="6"
                  style="width: 100%"
                  @update:value="(cantidad) => registrarCantidad(record.idProducto, cantidad)"
                />
              </template>
            </template>
          </Table>
          <p v-if="!conteo" class="text-xs text-muted-foreground">
            Inicia el conteo para ingresar las cantidades.
          </p>
        </template>

        <div v-if="conteo" class="flex flex-wrap gap-2">
          <Button
            type="primary"
            :disabled="!conteoCompleto || accionConteo === 'cancelar'"
            :loading="accionConteo === 'confirmar'"
            @click="confirmarConteo"
          >
            Confirmar conteo
          </Button>
        </div>
      </div>
    </Card>

    <Modal
      :open="pestanaActiva && operacion !== null"
      :title="operacion ? TITULO_OPERACION[operacion] : ''"
      :confirm-loading="guardando"
      ok-text="Registrar"
      cancel-text="Cancelar"
      @ok="guardarOperacion"
      @cancel="operacion = null"
    >
      <Space direction="vertical" :size="12" style="width: 100%">
        <label>
          {{ operacion === 'stockMinimo' ? 'Cantidad mínima' : 'Cantidad' }}
          <InputNumber
            v-model:value="form.cantidad"
            :min="operacion === 'stockMinimo' ? 0 : 0.000001"
            :precision="6"
            style="width: 100%"
          />
        </label>
        <template v-if="operacion === 'entrada'">
          <label>Código de lote<Input
              v-model:value="form.codigoLote"
              :maxlength="120"
          /></label>
          <label>
            Fecha de vencimiento
            <Input v-model:value="form.fechaVencimiento" type="date" />
          </label>
          <label>Referencia<Input v-model:value="form.referencia" :maxlength="160" /></label>
        </template>
        <template v-if="operacion === 'ajuste'">
          <Select
            :value="form.incrementar ? 'SUMAR' : 'RESTAR'"
            style="width: 100%"
            @change="(v) => (form.incrementar = v === 'SUMAR')"
          >
            <SelectOption value="SUMAR">Incrementar stock</SelectOption>
            <SelectOption value="RESTAR">Disminuir stock</SelectOption>
          </Select>
        </template>
        <template v-if="operacion === 'merma' || operacion === 'ajuste'">
          <label>Referencia *<Input
              v-model:value="form.referencia"
              :maxlength="160"
          /></label>
          <label>Motivo *<Input v-model:value="form.motivo" :maxlength="240" /></label>
        </template>
      </Space>
    </Modal>
  </Space>
</template>
