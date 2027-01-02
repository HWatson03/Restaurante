<script lang="ts" setup>
import type { TableColumnsType } from 'ant-design-vue';

import { computed, onActivated, onMounted, reactive, ref, watch } from 'vue';

import {
  Alert,
  Button,
  Card,
  Descriptions,
  DescriptionsItem,
  Input,
  InputNumber,
  message,
  Modal,
  Segmented,
  Space,
  Table,
  Tag,
} from 'ant-design-vue';

import * as api from '#/api/restaurante/caja';
import EncabezadoOperacion from '#/components/encabezado-operacion.vue';
import { useSesionStore } from '#/store/sesion';
import {
  diferenciaCierre,
  hayDiferencia,
  validarCierre,
  validarRetiro,
} from '#/utils/caja';
import { usePestanaActiva } from '#/utils/pestana-activa';
import {
  ejecutar,
  etiquetaEstado,
  formatearFechaHora,
  formatearMonto,
  intentar,
  requerir,
} from '#/utils/restaurante';

import DialogoAbrirCaja from './DialogoAbrirCaja.vue';
import DialogoRegistrarGasto from './DialogoRegistrarGasto.vue';

defineOptions({ name: 'Caja' });

const pestanaActiva = usePestanaActiva();

const sesion = useSesionStore();
const puedeAbrir = computed(() => sesion.tiene('caja.abrir'));
const puedeCerrar = computed(() => sesion.tiene('caja.cerrar'));
const puedeRetiros = computed(() => sesion.tiene('caja.retiros'));
const puedeGastos = computed(() => sesion.tiene('gastos.registrar'));
const puedeCorregir = computed(() => sesion.tiene('gastos.corregir'));

type Seccion = 'gastos' | 'sesiones';
const seccion = ref<Seccion>('sesiones');

const idSucursal = computed(() => sesion.idSucursal);

/* ---------- Sesiones ---------- */

const sesiones = ref<api.SesionCaja[]>([]);
const cargandoSesiones = ref(false);

async function cargarSesiones() {
  if (idSucursal.value === null) return;
  cargandoSesiones.value = true;
  const sucursal = idSucursal.value;
  const lista = await intentar(() => api.listarSesiones(sucursal));
  if (sucursal !== idSucursal.value) return;
  sesiones.value = lista ?? [];
  if (resumen.value?.idSesion !== sesionAbierta.value?.idSesion) resumen.value = null;
  await cargarTurno();
  if (sucursal === idSucursal.value) cargandoSesiones.value = false;
}

const sesionAbierta = computed(
  () => sesiones.value.find((s) => s.estado === 'ABIERTA') ?? null,
);

const miUsuario = computed(() => sesion.identidad?.idUsuario ?? null);
function esMia(s: api.SesionCaja) {
  return s.idResponsable !== null && s.idResponsable === miUsuario.value;
}
const esMiCaja = computed(
  () => !!sesionAbierta.value && esMia(sesionAbierta.value),
);

/* Turno: situación de la sucursal y desglose del efectivo esperado. */
const turno = ref<api.Turno | null>(null);
const resumen = ref<api.Resumen | null>(null);
const custodiaPendiente = computed(() => turno.value?.custodiaPendiente ?? null);
const disponibleCaja = computed(() => resumen.value?.efectivoEsperado ?? sesionAbierta.value?.efectivoEsperado ?? 0);
const esperadoCierre = disponibleCaja;
const diferenciaVista = computed(() =>
  diferenciaCierre(esperadoCierre.value, Number(formCierre.efectivoContado)),
);

// Claves de idempotencia: una por formulario abierto; se reutilizan en los reintentos.
const claveMovimiento = ref(api.nuevaClave());
const claveCorreccion = ref(api.nuevaClave());

async function cargarTurno() {
  if (idSucursal.value === null) return;
  const sucursal = idSucursal.value;
  const actual = await intentar(() => api.obtenerTurno(sucursal));
  if (sucursal !== idSucursal.value) return;
  turno.value = actual ?? null;
  const abierta = actual?.sesionAbierta;
  const datos = abierta ? await intentar(() => api.obtenerResumen(sucursal, abierta.idSesion)) : null;
  if (sucursal === idSucursal.value) resumen.value = datos ?? null;
}

const ventasQr = computed(() =>
  resumen.value?.ventasPorMetodo.find((p) => p.metodo === 'QR')?.monto ?? 0,
);

const columnasSesiones: TableColumnsType<api.SesionCaja> = [
  { key: 'id', title: 'Sesión', width: 90 },
  { key: 'apertura', title: 'Apertura', width: 170 },
  { key: 'fondo', title: 'Fondo inicial', width: 140 },
  { key: 'estado', title: 'Estado', width: 120 },
  { key: 'cierre', title: 'Cierre', width: 170 },
  { key: 'arqueo', title: 'Contado / Esperado', width: 190 },
  { key: 'diferencia', title: 'Diferencia', width: 130 },
  { key: 'motivo', title: 'Motivo de cierre', width: 220 },
];

const modalAbrir = ref(false);

/* ---------- Movimientos y cierre ---------- */

const modalMovimiento = ref<'deposito' | 'retiro' | null>(null);
const formMovimiento = reactive({ monto: 0 as number, referencia: '' });
const sesionOperada = ref<api.SesionCaja | null>(null);

function abrirMovimiento(
  tipo: 'deposito' | 'retiro',
  sesionCaja: api.SesionCaja,
) {
  sesionOperada.value = sesionCaja;
  Object.assign(formMovimiento, { monto: 0, referencia: '' });
  claveMovimiento.value = api.nuevaClave();
  modalMovimiento.value = tipo;
}

async function guardarMovimiento() {
  if (
    !modalMovimiento.value ||
    !sesionOperada.value ||
    idSucursal.value === null
  )
    return;
  if (!(formMovimiento.monto > 0) || !formMovimiento.referencia.trim()) {
    message.warning('Indique monto y referencia.');
    return;
  }
  if (modalMovimiento.value === 'retiro') {
    const error = validarRetiro({
      disponible: disponibleCaja.value,
      monto: Number(formMovimiento.monto),
    });
    if (error) {
      message.warning(error);
      return;
    }
  }
  const body = {
    monto: Number(formMovimiento.monto),
    referencia: formMovimiento.referencia.trim(),
  };
  const res = await intentar(() =>
    modalMovimiento.value === 'deposito'
      ? api.registrarDeposito(
          requerir(idSucursal.value),
          requerir(sesionOperada.value).idSesion,
          body,
          claveMovimiento.value,
        )
      : api.registrarRetiro(
          requerir(idSucursal.value),
          requerir(sesionOperada.value).idSesion,
          body,
          claveMovimiento.value,
        ),
  );
  if (res) {
    message.success(
      modalMovimiento.value === 'deposito'
        ? 'Depósito registrado'
        : 'Retiro registrado',
    );
    modalMovimiento.value = null;
    await cargarSesiones();
  }
}

const modalCierre = ref(false);
const formCierre = reactive({ efectivoContado: 0 as number, motivo: '' });

function abrirCierre(sesionCaja: api.SesionCaja) {
  sesionOperada.value = sesionCaja;
  Object.assign(formCierre, { efectivoContado: 0, motivo: '' });
  modalCierre.value = true;
}

async function cerrarCaja() {
  if (!sesionOperada.value || idSucursal.value === null) return;
  const error = validarCierre({
    contado: Number(formCierre.efectivoContado),
    esperado: esperadoCierre.value,
    motivo: formCierre.motivo,
  });
  if (error) {
    message.warning(error);
    return;
  }
  const res = await intentar(() =>
    api.cerrarSesion(
      requerir(idSucursal.value),
      requerir(sesionOperada.value).idSesion,
      {
        efectivoContado: Number(formCierre.efectivoContado),
        motivo: formCierre.motivo.trim() || undefined,
      },
    ),
  );
  if (res) {
    message.success(
      `Caja cerrada. Diferencia: ${formatearMonto(res.diferencia)}`,
    );
    modalCierre.value = false;
    await cargarSesiones();
  }
}

/* ---------- Gastos ---------- */

const gastos = ref<api.Gasto[]>([]);
const categorias = ref<api.CategoriaGasto[]>([]);
const cargandoGastos = ref(false);

async function cargarGastos() {
  if (idSucursal.value === null) return;
  cargandoGastos.value = true;
  const sucursal = idSucursal.value;
  const [g, c] = await Promise.all([
    intentar(() => api.listarGastos(requerir(idSucursal.value))),
    intentar(() => api.listarCategoriasGasto(requerir(idSucursal.value))),
  ]);
  if (sucursal !== idSucursal.value) return;
  gastos.value = g ?? [];
  categorias.value = c ?? [];
  cargandoGastos.value = false;
}

const columnasGastos: TableColumnsType<api.Gasto> = [
  { key: 'fecha', title: 'Fecha', width: 170 },
  { dataIndex: 'descripcion', key: 'descripcion', title: 'Descripción' },
  { key: 'metodo', title: 'Pago', width: 110 },
  { key: 'monto', title: 'Monto', width: 130 },
  { key: 'estado', title: 'Estado', width: 130 },
  { key: 'acciones', title: '', width: 130 },
];

const modalGasto = ref(false);

function abrirGasto() {
  modalGasto.value = true;
}

function alCrearCategoria(nueva: api.CategoriaGasto) {
  categorias.value = [...categorias.value, nueva];
}

async function alRegistrarGasto() {
  await cargarGastos();
  await cargarSesiones();
}

const gastoCorregir = ref<api.Gasto | null>(null);
const motivoCorreccion = ref('');
const corrigiendo = ref(false);

function abrirCorreccion(gasto: api.Gasto) {
  gastoCorregir.value = gasto;
  motivoCorreccion.value = '';
  claveCorreccion.value = api.nuevaClave();
}

async function corregir() {
  if (!gastoCorregir.value || idSucursal.value === null) return;
  if (!motivoCorreccion.value.trim()) {
    message.warning('Indique el motivo de la corrección.');
    return;
  }
  corrigiendo.value = true;
  const ok = await ejecutar(() =>
    api.corregirGasto(
      requerir(idSucursal.value),
      requerir(gastoCorregir.value).idGasto,
      motivoCorreccion.value.trim(),
      claveCorreccion.value,
    ),
  );
  corrigiendo.value = false;
  if (ok) {
    message.success('Gasto corregido (se revirtió el anterior)');
    gastoCorregir.value = null;
    await cargarGastos();
    await cargarSesiones();
  }
}

function actualizarCaja() {
  void cargarSesiones();
  void cargarGastos();
}
watch(idSucursal, () => {
  cargandoSesiones.value = false;
  cargandoGastos.value = false;
  sesiones.value = [];
  turno.value = null;
  resumen.value = null;
  gastos.value = [];
  categorias.value = [];
  modalMovimiento.value = null;
  modalAbrir.value = modalCierre.value = modalGasto.value = false;
  gastoCorregir.value = null;
  actualizarCaja();
});
onMounted(actualizarCaja);
onActivated(() => {
  if (!cargandoSesiones.value) actualizarCaja();
});
</script>

<template>
  <Space direction="vertical" :size="16" style="width: 100%">
    <EncabezadoOperacion
      titulo="Caja y gastos"
      icono="lucide:wallet"
      detalle="Consulta los turnos y registra los movimientos de caja."
    />
    <Segmented
      v-model:value="seccion"
      block
      :options="[
        { label: 'Sesiones de caja', value: 'sesiones' },
        { label: 'Gastos', value: 'gastos' },
      ]"
    />

    <Alert
      v-if="seccion === 'sesiones' && custodiaPendiente"
      type="warning"
      show-icon
      :message="`Hay ${formatearMonto(custodiaPendiente.montoPendiente)} pendientes de entregar de la caja #${custodiaPendiente.idSesionOrigen}.`"
      description="Al abrir la siguiente caja se transferirán a ella y la diferencia de apertura se registrará automáticamente."
    />

    <Card v-if="seccion === 'sesiones'" title="Mi caja">
      <template #extra>
        <Button :loading="cargandoSesiones" @click="cargarSesiones">Actualizar</Button>
      </template>
      <template v-if="sesionAbierta">
        <Tag color="green">Turno #{{ sesionAbierta.idSesion }} abierto</Tag>
        <span>{{ formatearFechaHora(sesionAbierta.fechaApertura) }}</span>
        <div v-if="resumen" class="saldos">
          <div class="esperado">
            Efectivo esperado en caja
            <strong>{{ formatearMonto(resumen.efectivoEsperado) }}</strong>
            <small>Incluye el fondo inicial y los movimientos de efectivo</small>
          </div>
          <div>Ventas en efectivo<strong>{{ formatearMonto(resumen.ventasEfectivo) }}</strong></div>
          <div>Ventas por QR<strong>{{ formatearMonto(ventasQr) }}</strong><small>Fuera del cajón</small></div>
        </div>
        <div class="my-4 flex flex-wrap gap-3">
          <Button v-if="puedeGastos && esMiCaja" size="large" type="primary" @click="abrirGasto">Registrar gasto</Button>
          <template v-if="puedeRetiros && esMiCaja">
            <Button size="large" @click="abrirMovimiento('deposito', sesionAbierta)">Depositar</Button>
            <Button size="large" @click="abrirMovimiento('retiro', sesionAbierta)">Retirar</Button>
          </template>
          <Button v-if="puedeCerrar && (esMiCaja || sesion.tiene('caja.cerrar_ajena'))" danger size="large" @click="abrirCierre(sesionAbierta)">Cerrar caja</Button>
        </div>
        <details v-if="resumen">
          <summary class="cursor-pointer py-2 font-medium">Desglose del turno · {{ resumen.cantidadVentas }} ventas</summary>
          <Descriptions :column="1" size="small" bordered>
            <DescriptionsItem label="Fondo inicial">{{ formatearMonto(resumen.fondoInicial) }}</DescriptionsItem>
            <DescriptionsItem label="Ventas en efectivo">+ {{ formatearMonto(resumen.ventasEfectivo) }}</DescriptionsItem>
            <DescriptionsItem label="Depósitos">+ {{ formatearMonto(resumen.depositos) }}</DescriptionsItem>
            <DescriptionsItem label="Devoluciones">− {{ formatearMonto(resumen.devolucionesEfectivo) }}</DescriptionsItem>
            <DescriptionsItem label="Retiros">− {{ formatearMonto(resumen.retiros) }}</DescriptionsItem>
            <DescriptionsItem label="Gastos en efectivo">− {{ formatearMonto(resumen.gastosEfectivo) }}</DescriptionsItem>
            <DescriptionsItem v-if="resumen.retirosCustodia" label="Retiros en custodia">− {{ formatearMonto(resumen.retirosCustodia) }}</DescriptionsItem>
          </Descriptions>
        </details>
      </template>
      <div v-else-if="!cargandoSesiones" class="flex flex-wrap items-center justify-between gap-3">
        <span>Sin turno abierto en esta sucursal</span>
        <Button v-if="puedeAbrir" size="large" type="primary" @click="modalAbrir = true">Abrir caja</Button>
      </div>
    </Card>

    <Card v-if="seccion === 'sesiones'" title="Historial de turnos">
      <Table
        :columns="columnasSesiones"
        :scroll="{ x: 820 }"
        :data-source="sesiones"
        :loading="cargandoSesiones"
        :pagination="{ pageSize: 10, showSizeChanger: false }"
        row-key="idSesion"
        size="middle"
      >
        <template #bodyCell="{ column, record }">
          <template v-if="column.key === 'id'">#{{ record.idSesion }}</template>
          <template v-else-if="column.key === 'apertura'">
{{
            formatearFechaHora(record.fechaApertura)
          }}
</template>
          <template v-else-if="column.key === 'fondo'">
{{
            formatearMonto(record.fondoInicial)
          }}
</template>
          <template v-else-if="column.key === 'estado'">
            <Tag :color="record.estado === 'ABIERTA' ? 'green' : 'default'">
{{
              etiquetaEstado(record.estado)
            }}
</Tag>
          </template>
          <template v-else-if="column.key === 'cierre'">
{{
            formatearFechaHora(record.fechaCierre)
          }}
</template>
          <template v-else-if="column.key === 'arqueo'">
            <span v-if="record.efectivoContado !== null">
              {{ formatearMonto(record.efectivoContado) }} /
              {{ formatearMonto(record.efectivoEsperado) }}
            </span>
            <span v-else class="text-muted-foreground">En curso</span>
          </template>
          <template v-else-if="column.key === 'diferencia'">
{{
            formatearMonto(record.diferencia)
          }}
</template>
          <template v-else-if="column.key === 'motivo'">
            {{ record.motivoCierre || '—' }}
          </template>
        </template>
      </Table>
    </Card>

    <Card v-else title="Gastos">
      <template #extra>
        <Button
          v-if="puedeGastos"
          type="primary"
          :disabled="!sesionAbierta || !esMiCaja"
          @click="abrirGasto"
          >
Registrar gasto
</Button>
      </template>
      <Alert
        v-if="sesionAbierta && !esMiCaja"
        type="warning"
        show-icon
        class="mb-4"
        message="La caja abierta está a cargo de otro cajero. Para registrar gastos, abra su propia caja."
      />
      <Alert
        v-if="!sesionAbierta"
        type="info"
        show-icon
        class="mb-4"
        message="Para registrar un gasto debe haber una caja abierta."
      />
      <Table
        :scroll="{ x: 780 }"
        :columns="columnasGastos"
        :data-source="gastos"
        :loading="cargandoGastos"
        :pagination="{ pageSize: 15, showSizeChanger: false }"
        row-key="idGasto"
        size="middle"
      >
        <template #bodyCell="{ column, record }">
          <template v-if="column.key === 'fecha'">
{{
            formatearFechaHora(record.fecha)
          }}
</template>
          <template v-else-if="column.key === 'metodo'">
{{
            record.metodoPago
          }}
</template>
          <template v-else-if="column.key === 'monto'">
{{
            formatearMonto(record.monto)
          }}
</template>
          <template v-else-if="column.key === 'estado'">
            <Tag :color="record.estado === 'REGISTRADO' ? 'blue' : 'default'">
{{
              etiquetaEstado(record.estado)
            }}
</Tag>
          </template>
          <template
            v-else-if="
              column.key === 'acciones' &&
              puedeCorregir &&
              record.estado === 'REGISTRADO'
            "
          >
            <Button size="small" @click="abrirCorreccion(record as api.Gasto)">
Corregir
</Button>
          </template>
        </template>
      </Table>
    </Card>

    <!-- Abrir caja -->
    <DialogoAbrirCaja
      :abierto="pestanaActiva && modalAbrir"
      :custodia-pendiente="custodiaPendiente"
      @update:abierto="modalAbrir = $event"
      @abierta="cargarSesiones"
    />

    <!-- Depósito / retiro -->
    <Modal
      :open="pestanaActiva && modalMovimiento !== null"
      :title="
        modalMovimiento === 'deposito'
          ? 'Depósito de efectivo'
          : 'Retiro de efectivo'
      "
      ok-text="Registrar"
      cancel-text="Cancelar"
      @ok="guardarMovimiento"
      @cancel="modalMovimiento = null"
    >
      <Space direction="vertical" style="width: 100%">
        <label>Monto (Bs) *<InputNumber
            v-model:value="formMovimiento.monto"
            :min="0.01"
            :precision="2"
            style="width: 100%"
        /></label>
        <label>Referencia *<Input
            v-model:value="formMovimiento.referencia"
            :maxlength="160"
        /></label>
        <Alert
          v-if="modalMovimiento === 'retiro'"
          type="info"
          show-icon
          :message="`Efectivo disponible: ${formatearMonto(disponibleCaja)}`"
        />
        <Alert
          v-if="!puedeRetiros"
          type="warning"
          show-icon
          message="Necesita el permiso «caja.retiros»."
        />
      </Space>
    </Modal>

    <!-- Cierre -->
    <Modal
      :open="pestanaActiva && modalCierre"
      @update:open="modalCierre = $event"
      title="Cerrar caja"
      ok-text="Cerrar caja"
      cancel-text="Cancelar"
      @ok="cerrarCaja"
    >
      <Alert v-if="sesion.tiene('cocina.consultar')" class="mb-3" type="info" message="El cierre libera las reservas sin pago. Los pedidos pagados siguen pendientes de entrega. Verifica los sobrantes en Cocina en vivo al abrir el próximo turno." />
      <Space direction="vertical" style="width: 100%">
        <Descriptions :column="1" size="small" bordered>
          <DescriptionsItem label="Efectivo esperado">
{{
            formatearMonto(esperadoCierre)
          }}
</DescriptionsItem>
          <DescriptionsItem label="Diferencia al contar">
            <Tag :color="hayDiferencia(diferenciaVista) ? 'orange' : 'green'">
{{
              diferenciaVista === 0 ? 'Cuadra' : (diferenciaVista > 0 ? 'Sobra ' : 'Falta ') + formatearMonto(Math.abs(diferenciaVista))
            }}
</Tag>
          </DescriptionsItem>
        </Descriptions>
        <label>Efectivo contado (Bs) *<InputNumber
            v-model:value="formCierre.efectivoContado"
            :min="0"
            :precision="2"
            style="width: 100%"
        /></label>
        <label>Motivo (obligatorio si hay diferencia)<Input
            v-model:value="formCierre.motivo"
            :maxlength="240"
        /></label>
      </Space>
    </Modal>

    <!-- Corregir gasto -->
    <Modal
      :open="pestanaActiva && gastoCorregir !== null"
      title="Corregir gasto"
      :confirm-loading="corrigiendo"
      ok-text="Corregir"
      cancel-text="Cancelar"
      @ok="corregir"
      @cancel="gastoCorregir = null"
    >
      <p class="mb-2">
        Se revierte el gasto #{{ gastoCorregir?.idGasto }} y queda registrado el
        motivo.
      </p>
      <Input
        v-model:value="motivoCorreccion"
        placeholder="Motivo de la corrección"
        :maxlength="240"
      />
    </Modal>

    <!-- Registrar gasto -->
    <DialogoRegistrarGasto
      :abierto="pestanaActiva && modalGasto"
      :categorias-iniciales="categorias"
      :disponible-caja="disponibleCaja"
      :es-mi-caja="esMiCaja"
      :sesion-abierta="sesionAbierta"
      @update:abierto="modalGasto = $event"
      @categoria-creada="alCrearCategoria"
      @registrado="alRegistrarGasto"
    />
  </Space>
</template>

<style scoped>
.saldos { display:grid; grid-template-columns:2fr 1fr 1fr; gap:12px; margin-top:16px; }
.saldos > div { padding:18px; border-radius:14px; background:rgb(120 130 150 / 10%); }
.saldos strong { display:block; font-size:clamp(18px,2vw,26px); font-variant-numeric:tabular-nums; overflow-wrap:anywhere; }
.saldos .esperado { color:white; background:linear-gradient(120deg,#104438,#11665c); }
.esperado strong { font-size:clamp(26px,3vw,36px); }
@media (max-width:900px) {
  .saldos { grid-template-columns:1fr 1fr; }
  .saldos > div { padding:12px; }
  .esperado { grid-column:1 / -1; }
}
</style>
