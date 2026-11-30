import type { UserInfo } from '@vben/types';

import { homePathPorRol } from '#/api/core/auth';
import { requestClient } from '#/api/request';

/**
 * `/api/auth/me` devuelve un `LoginResponse` con `token: null` (el token ya lo
 * tiene el cliente); aquí se completa la `UserInfo` que espera Vben.
 */
interface BackendMeResponse {
  idUsuario?: number;
  nombreCompleto?: string;
  rol?: string;
  username: string;
}

/** `UserInfo` de Vben más los campos de identidad que emite el backend. */
export interface SemfaUserInfo extends UserInfo {
  idUsuario?: number;
  nombreCompleto?: string;
}

export async function getUserInfoApi() {
  const data = await requestClient.get<BackendMeResponse>('/auth/me');
  const userInfo: SemfaUserInfo = {
    // El backend no expone avatar: el layout muestra las iniciales.
    avatar: '',
    desc: '',
    homePath: homePathPorRol(data.rol),
    idUsuario: data.idUsuario,
    nombreCompleto: data.nombreCompleto,
    realName: data.nombreCompleto || data.username,
    roles: data.rol ? [data.rol] : [],
    token: '',
    userId: String(data.idUsuario ?? ''),
    username: data.username,
  };
  return userInfo;
}
