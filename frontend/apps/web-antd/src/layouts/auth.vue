<script lang="ts" setup>
import type { ToolbarType } from '@vben/layouts';

import { computed } from 'vue';

import { AuthPageLayout } from '@vben/layouts';
import { preferences } from '@vben/preferences';

import { $t } from '#/locales';

const appName = computed(() => preferences.app.name);
const logo = computed(() => preferences.logo.source);
const logoDark = computed(() => preferences.logo.sourceDark);
/**
 * Widgets visibles en la toolbar del login.
 * Se ocultan la paleta de colores ('color'), la herramienta de alineación
 * ('layout') y el cambio de idioma ('language'). Para restaurar alguno, basta
 * con agregarlo de vuelta acá; el default del framework es
 * `['color', 'language', 'layout', 'theme']`.
 */
const toolbarList: ToolbarType[] = ['theme'];
</script>

<template>
  <AuthPageLayout
    :app-name="appName"
    :logo="logo"
    :logo-dark="logoDark"
    :page-description="$t('authentication.pageDesc')"
    :page-title="$t('authentication.pageTitle')"
    :toolbar-list="toolbarList"
  >
    <!-- Toolbar personalizada -->
    <!-- <template #toolbar></template> -->
  </AuthPageLayout>
</template>
