<script lang="ts" setup>
import { computed } from 'vue';

import { useAntdDesignTokens } from '@vben/hooks';
import { preferences, usePreferences } from '@vben/preferences';
import { TinyColor } from '@vben/utils';

import { App, ConfigProvider, theme } from 'ant-design-vue';

import NotificacionesApi from '#/components/notificaciones-api.vue';
import ServicioNoDisponible from '#/components/servicio-no-disponible.vue';
import SuplantacionBanner from '#/components/suplantacion-banner.vue';
import { antdLocale } from '#/locales';

defineOptions({ name: 'App' });

const { isDark } = usePreferences();
const { tokens } = useAntdDesignTokens();

// Elige el texto que ofrece mayor contraste sobre el color de acción.
const contraste = computed(() =>
  new TinyColor(preferences.theme.colorPrimary).getLuminance() > 0.179
    ? '#000'
    : '#fff',
);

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
    token: {
      ...tokens,
      borderRadius: 10,
    },
  };
});
</script>

<template>
  <ConfigProvider :locale="antdLocale" :theme="tokenTheme">
    <App :style="{ '--sistema-contraste': contraste }">
      <NotificacionesApi />
      <ServicioNoDisponible />
      <SuplantacionBanner />
      <RouterView />
    </App>
  </ConfigProvider>
</template>

<style>
.panel-sistema,
.acceso-sistema {
  --sistema-color: hsl(var(--primary));
  --sistema-hover: color-mix(in srgb, var(--sistema-color) 90%, var(--sistema-contraste));
  --sistema-acento: color-mix(in srgb, var(--sistema-color) 70%, hsl(var(--foreground)));
  --sistema-suave: color-mix(in srgb, var(--sistema-color) 13%, hsl(var(--background)));
  --sistema-sombra: 0 3px 12px hsl(var(--primary) / 6%);
  --sistema-fondo: color-mix(in srgb, var(--sistema-color) 44%, black);
}

.panel-sistema #__vben_main_content {
  background: hsl(var(--background-deep));
  font-variant-numeric: tabular-nums;
}

.panel-sistema .ant-card-bordered {
  border-radius: 16px;
  box-shadow: var(--sistema-sombra);
}

.panel-sistema .ant-card-head-title {
  font-weight: 700;
  letter-spacing: -0.02em;
}

.panel-sistema .ant-table-thead > tr > th {
  background: hsl(var(--muted));
  font-size: 13px;
  font-weight: 650;
}

.panel-sistema .ant-segmented {
  padding: 4px;
  background: hsl(var(--muted));
}

.panel-sistema .ant-segmented-item-label {
  padding: 6px 14px;
}

.panel-sistema .ant-segmented-item-selected {
  color: var(--sistema-acento);
  font-weight: 650;
}

.panel-sistema .ant-btn-lg {
  min-height: 44px;
}

.acceso-sistema button[aria-label="login"] {
  min-height: 44px;
  background-color: var(--sistema-color);
  color: var(--sistema-contraste);
}

.acceso-sistema button[aria-label="login"]:enabled:hover {
  background-color: var(--sistema-hover);
}

.panel-sistema :is(a, button, summary):focus-visible {
  outline: 3px solid var(--sistema-acento);
  outline-offset: 2px;
}

@media (prefers-reduced-motion: reduce) {
  :is(.panel-sistema, .acceso-sistema) :is(button, a, .side-content) {
    animation: none;
    transition: none;
  }
}
</style>
