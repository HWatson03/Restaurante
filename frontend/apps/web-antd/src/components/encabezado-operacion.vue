<script setup lang="ts">
import { IconifyIcon } from '@vben/icons';

defineProps<{ detalle: string; icono: string; titulo: string }>();
</script>

<template>
  <header class="encabezado-operacion">
    <span><IconifyIcon :icon="icono" aria-hidden="true" class="size-6" /></span>
    <div>
      <h1>{{ titulo }}</h1>
      <p>{{ detalle }}</p>
    </div>
  </header>
</template>

<style scoped>
.encabezado-operacion {
  display: flex;
  align-items: center;
  gap: 14px;
}

span {
  display: grid;
  flex: 0 0 50px;
  height: 50px;
  place-items: center;
  border-radius: 16px;
  background: var(--sistema-suave);
  color: var(--sistema-acento);
}

h1 {
  margin: 0;
  font-size: clamp(22px, 3vw, 28px);
  font-weight: 750;
  letter-spacing: -0.035em;
  line-height: 1.2;
}

p {
  margin: 4px 0 0;
  color: hsl(var(--muted-foreground));
  font-size: 14px;
}
</style>
