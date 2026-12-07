<script lang="ts" setup>
import type { TableColumnsType } from 'ant-design-vue';

import { computed, onMounted, reactive, ref } from 'vue';

import {
  Button,
  Card,
  Input,
  InputNumber,
  Segmented,
  Space,
  Table,
  message,
} from 'ant-design-vue';

import * as rep from '#/api/restaurante/reportes';
import { useSesionStore } from '#/store/sesion';
import {
  descargarBlob,
  etiquetaEstado,
  formatearCantidad,
  formatearFechaHora,
  formatearMonto,
  hoyISO,
  intentar,
  requerir,
} from '#/utils/restaurante';

defineOptions({ name: 'Reportes' });

const sesion = useSesionStore();

type Tipo =
  | 'cajas'
  | 'consumos'
  | 'consumos-por-plato'
  | 'existencias'
  | 'gastos'
  | 'pagos'
  | 'ventas';

const TIPOS: { label: string; value: Tipo }[] = [
  { label: 'Ventas por día', value: 'ventas' },
  { label: 'Pagos', value: 'pagos' },
  { label: 'Cajas', value: 'cajas' },
  { label: 'Gastos', value: 'gastos' },
  { label: 'Consumos', value: 'consumos' },
  { label: 'Consumo por plato', value: 'consumos-por-plato' },
  { label: 'Existencias', value: 'existencias' },
];

const tipo = ref<Tipo>('ventas');

const filtro = reactive({
  desde: hoyISO(),
  hasta: hoyISO(),
  idSesionCaja: undefined as undefined | number,
});

const cargando = ref(false);
const filas = ref<Record<string, unknown>[]>([]);
const generadoEn = ref<null | string>(null);

const filtroApi = computed<rep.FiltroReporte | null>(() =>
  sesion.idSucursal === null
    ? null
    : {
        desde: filtro.desde,
        hasta: filtro.hasta,
        idSesionCaja: filtro.idSesionCaja,
        idSucursal: sesion.idSucursal,
      },
);

async function generar() {
  if (!filtroApi.value) return;
  cargando.value = true;
  const res = await intentar(() =>
    rep.informe<Record<string, unknown>>(tipo.value, requerir(filtroApi.value)),
  );
  cargando.value = false;
  if (res) {
    filas.value = res.filas;
    generadoEn.value = res.generadoEn;
  }
}

async function exportar(formato: 'pdf' | 'xlsx') {
  if (!filtroApi.value) return;
  const blob = await intentar(() =>
    rep.exportarInforme(tipo.value, requerir(filtroApi.value), formato),
  );
  if (blob) {
    descargarBlob(
      blob,
      `${tipo.value}-${filtro.desde}_${filtro.hasta}.${formato}`,
    );
  } else {
    message.error('No se pudo exportar el informe.');
  }
}

/** Columnas por tipo de informe. Cada una sabe cómo presentar su valor. */
type Col = {
  clave: string;
  formato?: 'cantidad' | 'fecha' | 'fechaHora' | 'monto' | 'estado';
  titulo: string;
};
const COLUMNAS: Record<Tipo, Col[]> = {
  cajas: [
    { clave: 'idSesionCaja', titulo: 'Sesión' },
    { clave: 'apertura', formato: 'fechaHora', titulo: 'Apertura' },
    { clave: 'cierre', formato: 'fechaHora', titulo: 'Cierre' },
    { clave: 'fondoInicial', formato: 'monto', titulo: 'Fondo' },
    { clave: 'ventasEfectivo', formato: 'monto', titulo: 'Ventas efectivo' },
    { clave: 'devoluciones', formato: 'monto', titulo: 'Devoluciones' },
    { clave: 'gastos', formato: 'monto', titulo: 'Gastos' },
    { clave: 'retiros', formato: 'monto', titulo: 'Retiros' },
    { clave: 'efectivoEsperado', formato: 'monto', titulo: 'Esperado' },
    { clave: 'efectivoContado', formato: 'monto', titulo: 'Contado' },
    { clave: 'diferencia', formato: 'monto', titulo: 'Diferencia' },
  ],
  consumos: [
    { clave: 'fecha', formato: 'fechaHora', titulo: 'Fecha' },
    { clave: 'idSesionCaja', titulo: 'Sesión' },
    { clave: 'producto', titulo: 'Producto' },
    { clave: 'tipo', formato: 'estado', titulo: 'Tipo' },
    { clave: 'cantidad', formato: 'cantidad', titulo: 'Cantidad' },
    { clave: 'unidad', titulo: 'Unidad' },
    { clave: 'referencia', titulo: 'Referencia' },
  ],
  'consumos-por-plato': [
    { clave: 'fechaOperativa', formato: 'fecha', titulo: 'Fecha operativa' },
    { clave: 'idSesionCaja', titulo: 'Sesión' },
    { clave: 'plato', titulo: 'Plato' },
    { clave: 'insumo', titulo: 'Insumo' },
    { clave: 'cantidad', formato: 'cantidad', titulo: 'Cantidad' },
    { clave: 'referencia', titulo: 'Referencia' },
  ],
  existencias: [
    { clave: 'producto', titulo: 'Producto' },
    { clave: 'saldoInicial', formato: 'cantidad', titulo: 'Saldo inicial' },
    { clave: 'entradas', formato: 'cantidad', titulo: 'Entradas' },
    { clave: 'salidas', formato: 'cantidad', titulo: 'Salidas' },
    { clave: 'saldoFinal', formato: 'cantidad', titulo: 'Saldo final' },
  ],
  gastos: [
    { clave: 'fecha', formato: 'fechaHora', titulo: 'Fecha' },
    { clave: 'idSesionCaja', titulo: 'Sesión' },
    { clave: 'descripcion', titulo: 'Descripción' },
    { clave: 'metodoPago', titulo: 'Pago' },
    { clave: 'monto', formato: 'monto', titulo: 'Monto' },
    { clave: 'estado', formato: 'estado', titulo: 'Estado' },
  ],
  pagos: [
    { clave: 'metodo', titulo: 'Método' },
    { clave: 'monto', formato: 'monto', titulo: 'Monto' },
  ],
  ventas: [
    { clave: 'fechaOperativa', formato: 'fecha', titulo: 'Fecha operativa' },
    { clave: 'idSesionCaja', titulo: 'Sesión' },
    { clave: 'cantidadVentas', formato: 'cantidad', titulo: 'Ventas' },
    { clave: 'ventasBrutas', formato: 'monto', titulo: 'Brutas' },
    { clave: 'devoluciones', formato: 'monto', titulo: 'Devoluciones' },
    { clave: 'ventasNetas', formato: 'monto', titulo: 'Netas' },
    { clave: 'pagosEfectivo', formato: 'monto', titulo: 'Efectivo' },
    { clave: 'pagosQr', formato: 'monto', titulo: 'QR' },
    { clave: 'reembolsosEfectivo', formato: 'monto', titulo: 'Reembolsos' },
  ],
};

const columnas = computed<TableColumnsType<Record<string, unknown>>>(() =>
  COLUMNAS[tipo.value].map((c) => ({
    dataIndex: c.clave,
    key: c.clave,
    title: c.titulo,
  })),
);

function celda(valor: unknown, formato?: Col['formato']) {
  if (valor === null || valor === undefined) return '—';
  switch (formato) {
    case 'monto': {
      return formatearMonto(valor as number);
    }
    case 'cantidad': {
      return formatearCantidad(valor as number);
    }
    case 'fecha': {
      return String(valor);
    }
    case 'fechaHora': {
      return formatearFechaHora(String(valor));
    }
    case 'estado': {
      return etiquetaEstado(String(valor));
    }
    default: {
      return String(valor);
    }
  }
}

function formatoDe(clave: string): Col['formato'] {
  return COLUMNAS[tipo.value].find((c) => c.clave === clave)?.formato;
}

onMounted(() => {
  void generar();
});
</script>

<template>
  <Space direction="vertical" :size="16" style="width: 100%">
    <Card title="Reportes">
      <Space direction="vertical" :size="12" style="width: 100%">
        <Segmented v-model:value="tipo" :options="TIPOS" @change="generar" />
        <Space wrap>
          <label
            >Desde<Input
              v-model:value="filtro.desde"
              type="date"
              style="width: 160px; margin-left: 8px"
          /></label>
          <label
            >Hasta<Input
              v-model:value="filtro.hasta"
              type="date"
              style="width: 160px; margin-left: 8px"
          /></label>
          <label>
            Sesión de caja
            <InputNumber
              v-model:value="filtro.idSesionCaja"
              :min="1"
              :precision="0"
              placeholder="Todas"
              style="width: 130px"
            />
          </label>
          <Button type="primary" :loading="cargando" @click="generar"
            >Generar</Button
          >
          <Button :disabled="!filas.length" @click="exportar('pdf')"
            >PDF</Button
          >
          <Button :disabled="!filas.length" @click="exportar('xlsx')"
            >Excel</Button
          >
        </Space>
        <span v-if="generadoEn" class="text-xs text-gray-400">
          Generado {{ formatearFechaHora(generadoEn) }}
        </span>
      </Space>
    </Card>

    <Card>
      <Table
        :columns="columnas"
        :data-source="filas"
        :loading="cargando"
        :pagination="{ pageSize: 20, showSizeChanger: false }"
        :row-key="(r: Record<string, unknown>) => JSON.stringify(r)"
        size="middle"
        :scroll="{ x: 'max-content' }"
      >
        <template #bodyCell="{ column, record }">
          <template v-if="column.key">
            {{
              celda(
                record[column.key as string],
                formatoDe(column.key as string),
              )
            }}
          </template>
        </template>
      </Table>
    </Card>
  </Space>
</template>
