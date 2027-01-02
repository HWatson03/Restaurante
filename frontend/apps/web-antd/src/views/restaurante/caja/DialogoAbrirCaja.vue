<script lang="ts" setup>
import type * as api from '#/api/restaurante/caja';

import { computed, reactive, ref, watch } from 'vue';

import { Alert, InputNumber, message, Modal } from 'ant-design-vue';

import { abrirSesion } from '#/api/restaurante/caja';
import { useSesionStore } from '#/store/sesion';
import { diferenciaCierre } from '#/utils/caja';
import { formatearMonto, intentar } from '#/utils/restaurante';

const props = defineProps<{
  abierto: boolean;
  custodiaPendiente: api.Custodia | null;
}>();

const emit = defineEmits<{
  abierta: [sesion: api.SesionCaja];
  'update:abierto': [valor: boolean];
}>();

const sesion = useSesionStore();
const guardando = ref(false);
const form = reactive({ fondoInicial: 0 as number });

const diferenciaApertura = computed(() =>
  props.custodiaPendiente
    ? diferenciaCierre(
        props.custodiaPendiente.montoPendiente,
        Number(form.fondoInicial),
      )
    : 0,
);

watch(
  () => props.abierto,
  (abierto) => {
    if (abierto) {
      form.fondoInicial = props.custodiaPendiente?.montoPendiente ?? 0;
    }
  },
);

async function confirmar() {
  const idSucursal = sesion.idSucursal;
  if (idSucursal === null || guardando.value) return;
  guardando.value = true;
  const res = await intentar(() =>
    abrirSesion(idSucursal, {
      fondoInicial: Number(form.fondoInicial ?? 0),
      idResponsable: sesion.identidad?.idUsuario,
      idSesionOrigen: props.custodiaPendiente?.idSesionOrigen,
    }),
  );
  guardando.value = false;
  if (res && idSucursal === sesion.idSucursal) {
    message.success('Caja abierta');
    emit('update:abierto', false);
    emit('abierta', res);
  }
}
</script>

<template>
  <Modal
    :open="abierto"
    title="Abrir caja"
    ok-text="Abrir"
    cancel-text="Cancelar"
    :confirm-loading="guardando"
    @update:open="emit('update:abierto', $event)"
    @ok="confirmar"
  >
    <Alert
      v-if="custodiaPendiente"
      type="warning"
      show-icon
      class="mb-3"
      :message="`Se transferirán ${formatearMonto(custodiaPendiente.montoPendiente)} de la caja #${custodiaPendiente.idSesionOrigen}.`"
      :description="`Si el fondo contado no coincide, la diferencia de apertura (${formatearMonto(diferenciaApertura)}) quedará registrada.`"
    />
    <label class="grid gap-1.5 text-sm">
      <span class="font-medium">Fondo inicial (Bs) *</span>
      <InputNumber
        v-model:value="form.fondoInicial"
        :min="0"
        :precision="2"
        :disabled="guardando"
        style="width: 100%"
      />
    </label>
  </Modal>
</template>
