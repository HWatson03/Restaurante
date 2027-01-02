<script lang="ts" setup>
import type * as api from '#/api/restaurante/caja';

import { computed, reactive, ref, watch } from 'vue';

import {
  Button,
  Input,
  InputNumber,
  message,
  Modal,
  Select,
  SelectOption,
  Space,
} from 'ant-design-vue';

import {
  crearCategoriaGasto,
  listarCategoriasGasto,
  nuevaClave,
  registrarGasto as registrarGastoApi,
} from '#/api/restaurante/caja';
import { useSesionStore } from '#/store/sesion';
import { validarGasto } from '#/utils/caja';
import { intentar, requerir } from '#/utils/restaurante';

const props = defineProps<{
  abierto: boolean;
  categoriasIniciales?: api.CategoriaGasto[];
  disponibleCaja: number;
  esMiCaja: boolean;
  sesionAbierta: api.SesionCaja | null;
}>();

const emit = defineEmits<{
  categoriaCreada: [categoria: api.CategoriaGasto];
  registrado: [gasto: api.Gasto];
  'update:abierto': [valor: boolean];
}>();

const sesion = useSesionStore();
const puedeCategorias = computed(() =>
  sesion.tiene('gastos.categorias.administrar'),
);

const guardando = ref(false);
const cargandoCategorias = ref(false);
const categoriasLocales = ref<api.CategoriaGasto[]>([]);
const claveGasto = ref(nuevaClave());

const form = reactive({
  descripcion: '',
  fechaComprobante: '',
  idCategoria: undefined as number | undefined,
  metodoPago: 'EFECTIVO' as api.MetodoPagoGasto,
  monto: 0 as number,
  nuevaCategoria: '',
});

const categoriasVisibles = computed(() =>
  props.categoriasIniciales?.length
    ? props.categoriasIniciales
    : categoriasLocales.value,
);

async function cargarCategoriasSiFaltan() {
  const sucursal = sesion.idSucursal;
  if (
    sucursal === null ||
    props.categoriasIniciales?.length ||
    !sesion.tiene('gastos.consultar')
  ) {
    return;
  }
  cargandoCategorias.value = true;
  const lista = await intentar(() => listarCategoriasGasto(sucursal));
  if (sucursal === sesion.idSucursal) {
    categoriasLocales.value = lista ?? [];
    cargandoCategorias.value = false;
  }
}

watch(
  () => props.abierto,
  (abierto) => {
    if (!abierto) return;
    claveGasto.value = nuevaClave();
    Object.assign(form, {
      descripcion: '',
      fechaComprobante: '',
      idCategoria: undefined,
      metodoPago: 'EFECTIVO',
      monto: 0,
      nuevaCategoria: '',
    });
    void cargarCategoriasSiFaltan();
  },
);

async function crearCategoria() {
  const sucursal = sesion.idSucursal;
  if (!form.nuevaCategoria.trim() || sucursal === null) return;
  const res = await intentar(() =>
    crearCategoriaGasto(sucursal, form.nuevaCategoria.trim()),
  );
  if (res && sucursal === sesion.idSucursal) {
    form.idCategoria = res.idCategoria;
    form.nuevaCategoria = '';
    categoriasLocales.value = [...categoriasLocales.value, res];
    emit('categoriaCreada', res);
  }
}

async function confirmar() {
  const sucursal = sesion.idSucursal;
  if (!props.sesionAbierta || sucursal === null) {
    message.warning('Debe haber una caja abierta para registrar gastos.');
    return;
  }
  if (!props.esMiCaja) {
    message.warning('La caja abierta está a cargo de otro cajero.');
    return;
  }
  if (!form.idCategoria || !form.descripcion.trim() || !(form.monto > 0)) {
    message.warning('Complete categoría, descripción y monto.');
    return;
  }
  const errorGasto = validarGasto({
    disponible: props.disponibleCaja,
    metodo: form.metodoPago,
    monto: Number(form.monto),
  });
  if (errorGasto) {
    message.warning(errorGasto);
    return;
  }
  guardando.value = true;
  const res = await intentar(() =>
    registrarGastoApi(
      sucursal,
      requerir(props.sesionAbierta).idSesion,
      {
        descripcion: form.descripcion.trim(),
        fechaComprobante: form.fechaComprobante || undefined,
        idCategoria: requerir(form.idCategoria),
        metodoPago: form.metodoPago,
        monto: Number(form.monto),
      },
      claveGasto.value,
    ),
  );
  guardando.value = false;
  if (res && sucursal === sesion.idSucursal) {
    message.success('Gasto registrado');
    emit('update:abierto', false);
    emit('registrado', res);
  }
}
</script>

<template>
  <Modal
    :open="abierto"
    title="Registrar gasto"
    :confirm-loading="guardando"
    ok-text="Registrar"
    cancel-text="Cancelar"
    @update:open="emit('update:abierto', $event)"
    @ok="confirmar"
  >
    <Space direction="vertical" :size="12" style="width: 100%">
      <label>
        Categoría *
        <Select
          v-model:value="form.idCategoria"
          :loading="cargandoCategorias"
          style="width: 100%"
          placeholder="Seleccione"
        >
          <SelectOption
            v-for="c in categoriasVisibles"
            :key="c.idCategoria"
            :value="c.idCategoria"
          >
            {{ c.nombre }}
          </SelectOption>
        </Select>
      </label>
      <Space v-if="puedeCategorias">
        <Input
          v-model:value="form.nuevaCategoria"
          placeholder="Nueva categoría"
          :maxlength="100"
          style="width: 220px"
        />
        <Button size="small" @click="crearCategoria">Crear categoría</Button>
      </Space>
      <label>
        Descripción *
        <Input v-model:value="form.descripcion" :maxlength="240" />
      </label>
      <label>
        Método de pago *
        <Select v-model:value="form.metodoPago" style="width: 100%">
          <SelectOption value="EFECTIVO">Efectivo (sale de caja)</SelectOption>
          <SelectOption value="OTRO">Otro (no afecta caja)</SelectOption>
        </Select>
      </label>
      <label>
        Monto (Bs) *
        <InputNumber
          v-model:value="form.monto"
          :min="0.01"
          :precision="2"
          style="width: 100%"
        />
      </label>
      <label>
        Fecha del comprobante
        <Input v-model:value="form.fechaComprobante" type="date" />
      </label>
    </Space>
  </Modal>
</template>
