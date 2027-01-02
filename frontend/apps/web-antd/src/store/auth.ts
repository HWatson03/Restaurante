import type { Recordable, UserInfo } from '@vben/types';

import { ref } from 'vue';
import { useRouter } from 'vue-router';

import { LOGIN_PATH } from '@vben/constants';
import { preferences } from '@vben/preferences';
import { useAccessStore, useUserStore } from '@vben/stores';

import { defineStore, getActivePinia } from 'pinia';

import * as acceso from '#/api/restaurante/acceso';
import { useSesionStore } from '#/store/sesion';
import { resolverRutaInicial } from '#/utils/inicio-perfil';
import {
  CLAVE_RESPALDO_JEFE,
  leerRespaldo,
  type RespaldoJefe,
} from '#/utils/suplantacion';

/** Ruta a la que se obliga al usuario cuando debe cambiar su contraseña. */
export const RUTA_CAMBIAR_PASSWORD = '/cambiar-password';

/** Hay una sesión de jefe guardada: la pestaña está usando el sistema como otro usuario. */
export function estaSuplantando() {
  return leerRespaldo(sessionStorage.getItem(CLAVE_RESPALDO_JEFE)) !== null;
}

export function nombreDelJefeGuardado() {
  return leerRespaldo(sessionStorage.getItem(CLAVE_RESPALDO_JEFE))?.nombre ?? '';
}

/** Resetea solo stores compatibles con Pinia Options API. */
function resetStoresCompatibles() {
  const stores = getActivePinia()?._s;
  if (!stores) return;

  for (const store of stores.values()) {
    if (typeof store.$reset !== 'function') continue;
    try {
      store.$reset();
    } catch {
      // Un store defectuoso no debe impedir limpiar los demás al cerrar sesión.
    }
  }
}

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
      // Un inicio de sesión normal descarta cualquier respaldo de suplantación anterior.
      sessionStorage.removeItem(CLAVE_RESPALDO_JEFE);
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
    sessionStorage.removeItem(CLAVE_RESPALDO_JEFE);
    resetStoresCompatibles();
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
      homePath: resolverRutaInicial(identidad.permisos),
      realName: identidad.nombreUsuario,
      roles: identidad.permisos,
      token: accessStore.accessToken ?? '',
      userId: String(identidad.idUsuario),
      username: identidad.nombreUsuario,
    };
    userStore.setUserInfo(userInfo);
    return userInfo;
  }

  /**
   * Jefe del sistema: entra como `idUsuario` sin contraseña. Guarda la sesión propia en
   * sessionStorage para poder volver después sin volver a escribir credenciales.
   */
  async function entrarComo(idUsuario: number, idSucursal: number) {
    const respaldo: RespaldoJefe = {
      accessToken: accessStore.accessToken ?? '',
      nombre: sesion.identidad?.nombreUsuario ?? '',
      refreshToken: accessStore.refreshToken ?? '',
    };
    const token = await acceso.suplantarUsuario(idUsuario, idSucursal);
    sessionStorage.setItem(CLAVE_RESPALDO_JEFE, JSON.stringify(respaldo));
    accessStore.setAccessToken(token.accessToken);
    accessStore.setRefreshToken(token.refreshToken);
    accessStore.setIsAccessChecked(false);
    const userInfo = await fetchUserInfo(false);
    await router.push(userInfo.homePath || preferences.app.defaultHomePath);
  }

  /** Termina la suplantación: cierra la sesión suplantada y restaura la del jefe. */
  async function volverASesionPropia() {
    const respaldo = leerRespaldo(sessionStorage.getItem(CLAVE_RESPALDO_JEFE));
    if (!respaldo) return;
    try {
      await acceso.logout();
    } catch {
      // Si el token suplantado ya no vale, igual se restaura la sesión del jefe.
    }
    sessionStorage.removeItem(CLAVE_RESPALDO_JEFE);
    // El access del jefe puede haber vencido: se renueva con su refresh antes de restaurar.
    const renovado = await acceso.renovarSesion(respaldo.refreshToken);
    accessStore.setAccessToken(renovado.accessToken);
    accessStore.setRefreshToken(renovado.refreshToken);
    accessStore.setIsAccessChecked(false);
    const userInfo = await fetchUserInfo(false);
    await router.push(userInfo.homePath || preferences.app.defaultHomePath);
  }

  function $reset() {
    loginLoading.value = false;
  }

  return {
    $reset,
    authLogin,
    entrarComo,
    fetchUserInfo,
    loginLoading,
    logout,
    volverASesionPropia,
  };
});
