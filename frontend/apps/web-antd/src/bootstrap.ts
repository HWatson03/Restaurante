import { createApp, watchEffect } from 'vue';

import { registerAccessDirective } from '@vben/access';
import { registerLoadingDirective } from '@vben/common-ui/es/loading';
import { preferences } from '@vben/preferences';
import { initStores } from '@vben/stores';
import '@vben/styles';
import '@vben/styles/antd';

import { useTitle } from '@vueuse/core';

import { $t, setupI18n } from '#/locales';

import { initComponentAdapter } from './adapter/component';
import { initSetupVbenForm } from './adapter/form';
import { RESTAURANTE_API_URL } from './api/request';
import App from './app.vue';
import { router } from './router';

async function bootstrap(namespace: string) {
  try {
    const respuesta = await fetch(`${RESTAURANTE_API_URL}/v1/restaurante/logo`, { cache: 'no-store' });
    if (respuesta.ok) {
      const logo = URL.createObjectURL(await respuesta.blob());
      preferences.logo.source = logo;
      preferences.logo.sourceDark = logo;
    }
  } catch {
    // El logo de la plantilla permanece como valor por defecto.
  }
  // Inicializar adaptadores de componentes
  await initComponentAdapter();

  // Inicializar componentes de formulario
  await initSetupVbenForm();

  // // Configuración por defecto de modales
  // setDefaultModalProps({
  //   fullscreenButton: false,
  // });
  // // Configuración por defecto de drawers
  // setDefaultDrawerProps({
  //   zIndex: 1020,
  // });

  const app = createApp(App);

  // Registrar directiva v-loading
  registerLoadingDirective(app, {
    loading: 'loading', // Aquí se puede personalizar el nombre de la directiva, o pasar false explícitamente para no registrarla
    spinning: 'spinning',
  });

  // Configuración de internacionalización i18n
  await setupI18n(app);

  // Configurar pinia-store
  await initStores(app, { namespace });

  // Instalar directiva de permisos
  registerAccessDirective(app);

  // Inicializar tippy
  const { initTippy } = await import('@vben/common-ui/es/tippy');
  initTippy(app);

  // Configurar rutas y guards de navegación
  app.use(router);

  // Configurar plugin Motion
  const { MotionPlugin } = await import('@vben/plugins/motion');
  app.use(MotionPlugin);

  // Actualizar el título dinámicamente
  watchEffect(() => {
    if (preferences.app.dynamicTitle) {
      const routeTitle = router.currentRoute.value.meta?.title;
      const pageTitle =
        (routeTitle ? `${$t(routeTitle)} - ` : '') + preferences.app.name;
      useTitle(pageTitle);
    }
  });

  app.mount('#app');
}

export { bootstrap };
