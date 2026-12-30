<script lang="ts" setup>
import { computed } from 'vue';

import { useAntdDesignTokens } from '@vben/hooks';
import { preferences, usePreferences } from '@vben/preferences';

import { App, ConfigProvider, theme } from 'ant-design-vue';

import NotificacionesApi from '#/components/notificaciones-api.vue';
import ServicioNoDisponible from '#/components/servicio-no-disponible.vue';
import SuplantacionBanner from '#/components/suplantacion-banner.vue';
import { antdLocale } from '#/locales';

defineOptions({ name: 'App' });

const { isDark } = usePreferences();
const { tokens } = useAntdDesignTokens();

const tokenTheme = computed(() => {
  const algorithm = isDark.value
    ? [theme.darkAlgorithm]
    : [theme.defaultAlgorithm];

  // Algoritmo de modo compacto de antd
  if (preferences.app.compact) {
    algorithm.push(theme.compactAlgorithm);
  }

  return {
    algorithm,
    token: tokens,
  };
});
</script>

<template>
  <ConfigProvider :locale="antdLocale" :theme="tokenTheme">
    <App>
      <NotificacionesApi />
      <ServicioNoDisponible />
      <SuplantacionBanner />
      <RouterView />
    </App>
  </ConfigProvider>
</template>
