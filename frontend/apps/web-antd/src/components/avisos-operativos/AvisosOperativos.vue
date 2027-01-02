<script setup lang="ts">
import type { AvisoOperativo } from './avisos';

import { computed } from 'vue';

import { Button } from 'ant-design-vue';

import { agruparAvisos } from './avisos';
import ControlSonido from './ControlSonido.vue';

const props = defineProps<{
  avisos: readonly AvisoOperativo[];
  idSucursal: null | number;
  vigente: boolean;
}>();
const emit = defineEmits<{ atender: [aviso: AvisoOperativo] }>();
const grupos = computed(() => agruparAvisos(props.avisos, props.idSucursal));
const claves = computed(() => props.vigente && props.idSucursal !== null
  ? grupos.value.map(({ clave }) => clave)
  : null);
const etiquetas = { alta: 'Urgente', media: 'Revisar', normal: 'Información' };
</script>

<template>
  <section v-if="idSucursal !== null" aria-label="Avisos operativos">
    <header>
      <h2>Avisos <span v-if="vigente">({{ grupos.length }})</span></h2>
      <ControlSonido :key="idSucursal" :claves="claves" />
    </header>
    <p v-if="!vigente" role="status">Esperando datos actualizados…</p>
    <p v-else-if="!grupos.length" role="status">Sin avisos pendientes.</p>
    <ul v-else aria-live="polite" aria-relevant="additions text">
      <li v-for="{ aviso, clave } in grupos" :key="clave" :class="aviso.prioridad">
        <div>
          <strong>{{ etiquetas[aviso.prioridad] }} · {{ aviso.titulo }}</strong>
          <p>{{ aviso.detalle }}</p>
        </div>
        <Button v-if="aviso.accion" size="large" @click="emit('atender', aviso)">
          {{ aviso.accion }}
        </Button>
      </li>
    </ul>
  </section>
</template>

<style scoped>
header, li {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding-block: 12px;
}
h2 { font-size: 20px; font-weight: 700; }
ul { display: grid; gap: 10px; margin: 0; padding: 0; }
li {
  padding-inline: 16px;
  border-inline-start: 5px solid hsl(var(--primary));
  border-radius: 12px;
  background: hsl(var(--card));
}
li.alta { border-color: hsl(var(--destructive)); }
li.media { border-color: hsl(var(--warning)); }
li > div { flex: 1 1 200px; overflow-wrap: anywhere; }
p { margin: 4px 0 0; color: hsl(var(--muted-foreground)); }
</style>
