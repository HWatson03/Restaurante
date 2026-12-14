<script lang="ts" setup>
import { computed, onBeforeUnmount, watch } from 'vue';

import { Alert, Button, message } from 'ant-design-vue';

import { verificarServicio } from '#/api/request';
import {
  esperaEntreVerificaciones,
  estadoServicio,
  marcarCaido,
  marcarOperativo,
  MENSAJE_NO_DISPONIBLE,
} from '#/utils/disponibilidad';

defineOptions({ name: 'ServicioNoDisponible' });

const caido = computed(() => estadoServicio.caido);
let temporizador: ReturnType<typeof setTimeout> | undefined;

function programarVerificacion() {
  clearTimeout(temporizador);
  if (!estadoServicio.caido) return;
  temporizador = setTimeout(
    () => void verificar(),
    esperaEntreVerificaciones(estadoServicio.intentosFallidos),
  );
}

/** Pregunta al servidor si volvió. Sin argumentos: lo usan el temporizador y el botón. */
async function verificar() {
  clearTimeout(temporizador);
  const disponible = await verificarServicio();
  if (disponible) {
    marcarOperativo();
    message.success('Conexión restablecida.');
    return;
  }
  marcarCaido();
  programarVerificacion();
}

watch(caido, (valor) => {
  if (valor) programarVerificacion();
  else clearTimeout(temporizador);
});

onBeforeUnmount(() => clearTimeout(temporizador));
</script>

<template>
  <div v-if="caido" class="servicio-no-disponible">
    <Alert
      type="warning"
      banner
      show-icon
      :message="MENSAJE_NO_DISPONIBLE"
      description="Reintentando automáticamente. Si una operación estaba en curso, revise si quedó registrada antes de repetirla."
    >
      <template #action>
        <Button size="small" @click="verificar">Reintentar ahora</Button>
      </template>
    </Alert>
  </div>
</template>

<style scoped>
.servicio-no-disponible {
  position: sticky;
  top: 0;
  z-index: 1000;
}
</style>
