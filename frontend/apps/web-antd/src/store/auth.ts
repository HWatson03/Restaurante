import type { Recordable, UserInfo } from '@vben/types';

import { ref } from 'vue';
import { useRouter } from 'vue-router';

import { LOGIN_PATH } from '@vben/constants';
import { preferences } from '@vben/preferences';
import { resetAllStores, useAccessStore, useUserStore } from '@vben/stores';

import { defineStore } from 'pinia';

import * as acceso from '#/api/restaurante/acceso';
import { useSesionStore } from '#/store/sesion';

/** Ruta a la que se obliga al usuario cuando debe cambiar su contraseña. */
export const RUTA_CAMBIAR_PASSWORD = '/cambiar-password';

export const useAuthStore = defineStore('auth', () => {
  const accessStore = useAccessStore();
  const userStore = useUserStore();
  const sesion = useSesionStore();
  const router = useRouter();

  const loginLoading = ref(false);

  /**
   * Inicia sesión con las credenciales del formulario de Vben (`username`, `password`).
   * El backend devuelve el token; después se carga la identidad y los permisos
   * de la sucursal activa, que alimentan menús y rutas.
   */
  async function authLogin(
    params: Recordable<any>,
    onSuccess?: () => Promise<void> | void,
  ) {
    let userInfo: null | UserInfo = null;
    try {
      loginLoading.value = true;
      const token = await acceso.login(params.username, params.password);

      accessStore.setAccessToken(token.accessToken);
      accessStore.setRefreshToken(token.refreshToken);
      // Se fuerza la regeneración de menús y rutas para el nuevo usuario.
      accessStore.setIsAccessChecked(false);

      userInfo = await fetchUserInfo(token.debeCambiarPassword);

      if (token.debeCambiarPassword) {
        await router.push(RUTA_CAMBIAR_PASSWORD);
      } else if (onSuccess) {
        await onSuccess();
      } else {
        await router.push(userInfo.homePath || preferences.app.defaultHomePath);
      }
    } finally {
      loginLoading.value = false;
    }
    return { userInfo };
  }

  /** Cierra la sesión en el backend (revoca la sesión) y limpia el estado local. */
  async function logout(redirect: boolean = true) {
    try {
      await acceso.logout();
    } catch {
      // La sesión puede haber expirado: igual se limpia el estado local.
    }
    resetAllStores();
    sesion.limpiar();
    accessStore.setLoginExpired(false);

    await router.replace({
      path: LOGIN_PATH,
      query: redirect
        ? { redirect: encodeURIComponent(router.currentRoute.value.fullPath) }
        : {},
    });
  }

  /**
   * Carga `/acceso/yo` y deja la identidad, los permisos y la sucursal en los stores.
   * Los permisos se exponen como `roles` (para menús vía `meta.authority`) y como
   * `accessCodes` (para la directiva `v-access`).
   */
  async function fetchUserInfo(
    debeCambiarPassword = sesion.debeCambiarPassword,
  ) {
    const identidad = await acceso.yo();
    sesion.establecer(identidad, debeCambiarPassword);
    accessStore.setAccessCodes(identidad.permisos);

    const userInfo: UserInfo = {
      avatar: '',
      desc: `Sucursal #${identidad.idSucursal}`,
      homePath: '/inicio',
      realName: identidad.nombreUsuario,
      roles: identidad.permisos,
      token: accessStore.accessToken ?? '',
      userId: String(identidad.idUsuario),
      username: identidad.nombreUsuario,
    };
    userStore.setUserInfo(userInfo);
    return userInfo;
  }

  function $reset() {
    loginLoading.value = false;
  }

  return {
    $reset,
    authLogin,
    fetchUserInfo,
    loginLoading,
    logout,
  };
});
