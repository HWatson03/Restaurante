<script lang="ts" setup>
import { computed } from 'vue';

import { Alert, Button } from 'ant-design-vue';

import {
  estaSuplantando,
  nombreDelJefeGuardado,
  useAuthStore,
} from '#/store/auth';
import { useSesionStore } from '#/store/sesion';

defineOptions({ name: 'SuplantacionBanner' });

const sesion = useSesionStore();
const authStore = useAuthStore();

// Se recalcula al cambiar la identidad (al entrar o volver); el respaldo vive en sessionStorage.
const activo = computed(() => sesion.identidad !== null && estaSuplantando());

async function volver() {
  try {
    await authStore.volverASesionPropia();
  } catch {
    // El cliente HTTP ya muestra el motivo si la renovación falla.
  }
}
</script>

<template>
  <div v-if="activo" class="suplantacion-banner">
    <Alert
      type="error"
      banner
      show-icon
      :message="`Está usando el sistema como ${sesion.identidad?.nombreUsuario}.`"
      :description="`Sesión original: ${nombreDelJefeGuardado()}. Las acciones se registran a nombre de esta cuenta; el inicio de la suplantación queda en la auditoría.`"
    >
      <template #action>
        <Button size="small" @click="volver">Volver a mi sesión</Button>
      </template>
    </Alert>
  </div>
</template>

<style scoped>
.suplantacion-banner {
  position: sticky;
  top: 0;
  z-index: 999;
}
</style>
