<script lang="ts" setup>
import type { NotificationItem } from '@vben/layouts';

import { computed, ref, watch } from 'vue';
import { RouterLink, useRoute, useRouter } from 'vue-router';

import { AuthenticationLoginExpiredModal } from '@vben/common-ui';
import { useWatermark } from '@vben/hooks';
import { IconifyIcon } from '@vben/icons';
import {
  BasicLayout,
  GlobalSearch,
  LockScreen,
  Notification,
  UserDropdown,
} from '@vben/layouts';
import { preferences, usePreferences } from '@vben/preferences';
import {
  getTabKey,
  useAccessStore,
  useTabbarStore,
  useUserStore,
} from '@vben/stores';

import { $t } from '#/locales';
import { nombreSistema } from '#/nombre-sistema';
import { useAuthStore } from '#/store';
import { useSesionStore } from '#/store/sesion';
import LoginForm from '#/views/_core/authentication/login.vue';

const notifications = ref<NotificationItem[]>([]);

const route = useRoute();
const router = useRouter();
const userStore = useUserStore();
const authStore = useAuthStore();
const accessStore = useAccessStore();
const sesion = useSesionStore();
const tabbar = useTabbarStore();
const contextoSesion = computed(
  () => `${sesion.identidad?.idUsuario ?? ''}:${sesion.idSucursal ?? ''}`,
);
const contenidoConMargen = computed(() =>
  /^\/(administracion|caja|catalogo|cocina|inventario|reportes|ventas)(\/|$)/i.test(
    route.path,
  ),
);

watch(contextoSesion, () => tabbar.visitHistory.clear());

const destinosVolver: Record<string, string> = {
  Caja: 'a caja y gastos',
  Cocina: 'a cocina',
  Inicio: 'al inicio',
  Inventario: 'al inventario',
  Reportes: 'a reportes',
  Ventas: 'a ventas',
};

const pestanaAnterior = computed(() => {
  const actual = getTabKey(route);
  for (const clave of tabbar.visitHistory.toArray().reverse()) {
    if (clave === actual) continue;
    const pestana = tabbar.getTabs.find((tab) => tab.key === clave);
    if (!pestana) continue;

    const destino = router.resolve(pestana.fullPath || pestana.path);
    if (!destino.meta.keepAlive || destino.name !== pestana.name) continue;
    const permisos = destino.meta.authority;
    if (permisos?.length && !sesion.tieneAlguno(permisos)) continue;

    const titulo = destino.meta.title;
    if (!titulo) continue;
    const texto = destinosVolver[String(destino.name)] ?? `a ${titulo}`;
    return { ruta: destino.fullPath, texto: `Volver ${texto}` };
  }
  return undefined;
});

const { destroyWatermark, updateWatermark } = useWatermark();
const { globalSearchShortcutKey, isDark } = usePreferences();
const showDot = computed(() =>
  notifications.value.some((item) => !item.isRead),
);

const menus = computed(() => [
  {
    handler: () => {
      router.push({ name: 'Profile' });
    },
    icon: 'lucide:user',
    text: $t('page.auth.profile'),
  },
]);

const avatar = computed(() => {
  return userStore.userInfo?.avatar ?? preferences.app.defaultAvatar;
});

async function handleLogout() {
  await authStore.logout(false);
}

function handleNoticeClear() {
  notifications.value = [];
}

function markRead(id: number | string) {
  const item = notifications.value.find((item) => item.id === id);
  if (item) {
    item.isRead = true;
  }
}

function remove(id: number | string) {
  notifications.value = notifications.value.filter((item) => item.id !== id);
}

function handleMakeAll() {
  notifications.value.forEach((item) => (item.isRead = true));
}

const viewAll = () => {};

const handleClick = (item: NotificationItem) => {
  // Si el item de notificación tiene link, navegar al hacer clic
  if (item.link) {
    navigateTo(item.link, item.query, item.state);
  }
};

function navigateTo(
  link: string,
  query?: Record<string, any>,
  state?: Record<string, any>,
) {
  if (link.startsWith('http://') || link.startsWith('https://')) {
    // Link externo: abrir en nueva pestaña
    window.open(link, '_blank');
  } else {
    // Link de ruta interna: soporta parámetros query y state
    router.push({
      path: link,
      query: query || {},
      state,
    });
  }
}

watch(
  () => ({
    enable: preferences.app.watermark,
    content: preferences.app.watermarkContent,
    isDark: isDark.value,
  }),
  async ({ enable, content, isDark: isDarkValue }) => {
    if (enable) {
      const watermarkColor = isDarkValue
        ? 'rgba(255, 255, 255, 0.12)'
        : 'rgba(0, 0, 0, 0.12)';

      await updateWatermark({
        advancedStyle: {
          colorStops: [
            {
              color: watermarkColor,
              offset: 0,
            },
            {
              color: watermarkColor,
              offset: 1,
            },
          ],
          type: 'linear',
        },
        content:
          content ||
          `${userStore.userInfo?.username} - ${userStore.userInfo?.realName}`,
      });
    } else {
      destroyWatermark();
    }
  },
  {
    immediate: true,
  },
);
</script>

<template>
  <BasicLayout
    :key="contextoSesion"
    class="panel-sistema"
    :class="{ 'restaurante-con-margen': contenidoConMargen }"
    @clear-preferences-and-logout="handleLogout"
  >
    <template #logo-text>
      <span class="marca-sistema">{{ nombreSistema }}</span>
    </template>
    <template #sidebar-tools="{ compact, sidebar }">
      <GlobalSearch
        v-if="preferences.widget.globalSearch"
        :class="sidebar ? 'px-2 py-2' : 'ml-1'"
        :compact="compact"
        :enable-shortcut-key="globalSearchShortcutKey"
        :menus="accessStore.accessMenus"
        label="Buscar pantalla"
      />
    </template>
    <template #header-left-110>
      <RouterLink
        v-if="pestanaAnterior"
        :to="pestanaAnterior.ruta"
        :aria-label="pestanaAnterior.texto"
        :title="pestanaAnterior.texto"
        class="ml-2 inline-flex h-8 min-w-0 items-center gap-1.5 rounded-md border border-border px-2 text-sm text-foreground hover:bg-accent focus-visible:outline focus-visible:outline-2 focus-visible:outline-primary"
      >
        <IconifyIcon
          aria-hidden="true"
          class="size-4 shrink-0"
          icon="lucide:arrow-left"
        />
        <span class="truncate">{{ pestanaAnterior.texto }}</span>
      </RouterLink>
    </template>
    <template #user-dropdown>
      <UserDropdown
        :avatar
        :menus
        :text="userStore.userInfo?.realName"
        @logout="handleLogout"
        @clear-preferences-and-logout="handleLogout"
      />
    </template>
    <template #notification>
      <Notification
        :dot="showDot"
        :notifications="notifications"
        @clear="handleNoticeClear"
        @read="(item) => item.id && markRead(item.id)"
        @remove="(item) => item.id && remove(item.id)"
        @make-all="handleMakeAll"
        @on-click="handleClick"
        @view-all="viewAll"
      />
    </template>
    <template #extra>
      <AuthenticationLoginExpiredModal
        v-model:open="accessStore.loginExpired"
        :avatar
      >
        <LoginForm />
      </AuthenticationLoginExpiredModal>
    </template>
    <template #lock-screen>
      <LockScreen :avatar @to-login="handleLogout" />
    </template>
  </BasicLayout>
</template>

<style scoped>
/* El contenedor de RouterView queda debajo de la barra de pestañas de Vben. */
.restaurante-con-margen :deep(#__vben_main_content > .relative.h-full) {
  padding: clamp(0.75rem, 2.4vw, 2rem);
}

.marca-sistema {
  font-size: 20px;
  font-weight: 900;
  letter-spacing: -0.055em;
}

.panel-sistema :deep(.vben-menu-item.is-active) {
  background: var(--sistema-suave);
  color: var(--sistema-acento);
  font-weight: 700;
  box-shadow: inset 4px 0 var(--sistema-color);
}
</style>
