/**
 * Cliente HTTP de Restaurante.
 *
 * El backend (Spring Boot, `/api/v1/...`) responde con el cuerpo directo del
 * DTO (sin envoltorio) y, ante un error, con `ProblemDetail` (RFC 9457):
 * `{ title, status, detail, fieldErrors?, timestamp }`.
 *
 * - Éxito: se devuelve el cuerpo tal cual (`responseReturn: 'data'`).
 * - 401 fuera de `/auth/login`: la sesión expiró o fue revocada → se cierra sesión.
 * - Errores: se muestran con `detail` (o el primer error de campo).
 */
import type { RequestClientOptions } from '@vben/request';

import { useAppConfig } from '@vben/hooks';
import { preferences } from '@vben/preferences';
import { RequestClient } from '@vben/request';
import { useAccessStore } from '@vben/stores';

import {
  esCaidaDelServidor,
  marcarCaido,
  MENSAJE_ESCRITURA_NO_CONFIRMADA,
} from '#/utils/disponibilidad';
import { describirError } from '#/utils/errores';
import { notificarApi } from '#/utils/notificaciones-api';

const { apiURL } = useAppConfig(import.meta.env, import.meta.env.PROD);
export const RESTAURANTE_API_URL = apiURL;

/**
 * Comprueba si el backend responde. Usa `fetch` directo (no el cliente) para que
 * su propio fallo no vuelva a marcar la caída en bucle. Endpoint público y sin base de datos.
 */
export async function verificarServicio(): Promise<boolean> {
  try {
    const respuesta = await fetch(`${apiURL}/v1/openapi`, {
      cache: 'no-store',
      method: 'HEAD',
    });
    return respuesta.ok;
  } catch {
    return false;
  }
}

/** Rutas que no deben disparar el cierre de sesión ante un 401. */
const RUTAS_SIN_SESION = ['/v1/auth/login', '/v1/auth/initial-admin'];

let sesionExpirada = false;

function formatToken(token: null | string) {
  return token ? `Bearer ${token}` : null;
}

async function cerrarSesionExpirada() {
  if (sesionExpirada) return;
  sesionExpirada = true;
  const accessStore = useAccessStore();
  accessStore.setAccessToken(null);
  accessStore.setLoginExpired(false);
  const { useAuthStore } = await import('#/store');
  try {
    await useAuthStore().logout();
  } finally {
    sesionExpirada = false;
  }
}

function createRequestClient(baseURL: string, options?: RequestClientOptions) {
  const client = new RequestClient({ ...options, baseURL });

  client.addRequestInterceptor({
    fulfilled: async (config) => {
      const accessStore = useAccessStore();
      config.headers.Authorization = formatToken(accessStore.accessToken);
      config.headers['Accept-Language'] = preferences.app.locale;
      return config;
    },
  });

  client.addResponseInterceptor({
    fulfilled: (response) => response.data,
    rejected: async (error: any) => {
      const status: number | undefined = error?.response?.status;
      const url: string = error?.config?.url ?? '';
      const esRutaSinSesion = RUTAS_SIN_SESION.some((ruta) =>
        url.includes(ruta),
      );
      if (status === 401 && !esRutaSinSesion) {
        await cerrarSesionExpirada();
      }
      if (esCaidaDelServidor(error)) {
        // El aviso global explica la caída; aquí solo se avisa si una escritura pudo quedar sin confirmar.
        marcarCaido();
        const metodo = String(error?.config?.method ?? 'get').toLowerCase();
        if (metodo !== 'get') {
          notificarApi({
            mensaje: MENSAJE_ESCRITURA_NO_CONFIRMADA,
            persistente: true,
            tipo: 'warning',
            titulo: 'Operación sin confirmar',
          });
        }
        throw error;
      }
      const { titulo, mensaje } = describirError(error);
      notificarApi({ mensaje, tipo: 'error', titulo });
      throw error;
    },
  });

  return client;
}

export const requestClient = createRequestClient(apiURL, {
  responseReturn: 'data',
});

/** `PATCH`: RequestClient de vben no expone este verbo. */
export function patch<T = unknown>(
  url: string,
  data?: unknown,
  config?: Record<string, unknown>,
) {
  return requestClient.request<T>(url, { ...config, data, method: 'PATCH' });
}
