<script lang="ts" setup>
import { ref } from 'vue';

import { Button, Card, Space, Typography, message } from 'ant-design-vue';
import { preferences } from '@vben/preferences';

import * as api from '#/api/restaurante/logo';

defineOptions({ name: 'AdminLogo' });

const logoPredeterminado = preferences.logo.source;
const logoPredeterminadoOscuro = preferences.logo.sourceDark;
const archivo = ref<File>();
const guardando = ref(false);
const vistaPrevia = ref(preferences.logo.source);

function seleccionar(evento: Event) {
  const elegido = (evento.target as HTMLInputElement).files?.[0];
  if (!elegido) return;
  if (!['image/png', 'image/jpeg'].includes(elegido.type) || elegido.size > 2 * 1024 * 1024) {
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
    await api.subirLogo(archivo.value, crypto.randomUUID());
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
    await api.quitarLogo(crypto.randomUUID());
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
