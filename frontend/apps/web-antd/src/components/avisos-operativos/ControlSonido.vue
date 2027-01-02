<script lang="ts" setup>
import { IconifyIcon } from '@vben/icons';

import { usarSonido } from './sonido';

const props = defineProps<{ claves: null | readonly string[] }>();
const { activo, alternar, error } = usarSonido(() => props.claves);
</script>

<template>
  <button type="button" class="sonido" :aria-pressed="activo" @click="alternar">
    <IconifyIcon :icon="activo ? 'lucide:volume-2' : 'lucide:volume-x'" aria-hidden="true" />
    {{ activo ? 'Silenciar' : 'Activar sonido' }}
  </button>
  <span v-if="error" role="status">Sonido no disponible. Los avisos visuales siguen activos.</span>
</template>

<style scoped>
.sonido {
  display: inline-flex;
  min-height: 44px;
  align-items: center;
  gap: 8px;
  padding: 8px 12px;
  border: 1px solid hsl(var(--border));
  border-radius: 12px;
  font-size: 15px;
}
.sonido[aria-pressed='true'] { background: hsl(var(--primary) / 14%); }
.sonido:focus-visible { outline: 3px solid hsl(var(--primary)); }
</style>
