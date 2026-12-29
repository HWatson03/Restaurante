<script lang="ts" setup>
import { ref } from 'vue';

import { preferences } from '@vben/preferences';

import { Button, Card, message, Space, Typography } from 'ant-design-vue';

import * as api from '#/api/restaurante/logo';
import { nuevaClaveIdempotencia } from '#/utils/idempotencia';

defineOptions({ name: 'AdminLogo' });

const logoPredeterminado = preferences.logo.source;
const logoPredeterminadoOscuro = preferences.logo.sourceDark;
const archivo = ref<File>();
const guardando = ref(false);
const vistaPrevia = ref(preferences.logo.source);

function seleccionar(evento: Event) {
  const elegido = (evento.target as HTMLInputElement).files?.[0];
  if (!elegido) return;
  if (!['image/jpeg', 'image/png'].includes(elegido.type) || elegido.size > 2 * 1024 * 1024) {
    message.error('Selecciona un PNG o JPEG de hasta 2 MB.');
    return;
  }
  archivo.value = elegido;
  vistaPrevia.value = URL.createObjectURL(elegido);
}

async function subir() {
  if (!archivo.value) return;
  guardando.value = true;
  try {
    await api.subirLogo(archivo.value, nuevaClaveIdempotencia());
    const url = URL.createObjectURL(archivo.value);
    preferences.logo.source = url;
    preferences.logo.sourceDark = url;
    archivo.value = undefined;
    vistaPrevia.value = url;
    message.success('Logo actualizado.');
  } finally { guardando.value = false; }
}

async function quitar() {
  guardando.value = true;
  try {
    await api.quitarLogo(nuevaClaveIdempotencia());
    preferences.logo.source = logoPredeterminado;
    preferences.logo.sourceDark = logoPredeterminadoOscuro;
    vistaPrevia.value = logoPredeterminado;
    message.success('Logo personalizado quitado.');
  } finally { guardando.value = false; }
}
</script>

<template>
  <Card title="Logo del restaurante">
    <Space direction="vertical" size="middle">
      <Typography.Paragraph>PNG o JPEG, máximo 2 MB. Si no hay un logo personalizado se usa el logo predeterminado.</Typography.Paragraph>
      <img v-if="vistaPrevia" :src="vistaPrevia" alt="Vista previa del logo" style="max-width: 240px; max-height: 120px; object-fit: contain" />
      <input accept="image/png,image/jpeg" type="file" @change="seleccionar" />
      <Space>
        <Button type="primary" :disabled="!archivo" :loading="guardando" @click="subir">Subir logo</Button>
        <Button danger :loading="guardando" @click="quitar">Quitar logo personalizado</Button>
      </Space>
    </Space>
  </Card>
</template>
