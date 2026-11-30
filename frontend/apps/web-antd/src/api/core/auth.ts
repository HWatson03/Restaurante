import { baseRequestClient, requestClient } from '#/api/request';

/**
 * Respuesta real del backend: `LoginResponse` de
 * `com.example.proyecto.api.dto`, envuelta en `ApiResponse<T>`.
 * El interceptor de `requestClient` ya desenvuelve `ApiResponse`, así que aquí
 * se recibe directamente el `LoginResponse`.
 */
interface BackendLoginResponse {
  idUsuario?: number;
  nombreCompleto?: string;
  rol?: string;
  token: null | string;
  tokenType?: string;
  username: string;
}

export namespace AuthApi {
  /** Parámetros del endpoint de login */
  export interface LoginParams {
    password?: string;
    username?: string;
  }

  /** Usuario autenticado, con la forma que espera el store de Vben */
  export interface LoginResult {
    accessToken: string;
    idUsuario?: number;
    nombreCompleto?: string;
    /** El backend no emite refresh token */
    refreshToken: null;
    roles: string[];
    username: string;
  }
}

/** Roles canónicos que emite `RolResolver` en el backend. */
export const ROLES = {
  ADMIN: 'ADMIN',
  COORDINADOR: 'COORDINADOR',
  JURADO: 'JURADO',
} as const;

export type Rol = (typeof ROLES)[keyof typeof ROLES];

/** Ruta de inicio por rol, equivalente a las redirecciones del loginController legacy. */
export const HOME_PATH_POR_ROL: Record<string, string> = {
  [ROLES.ADMIN]: '/semfa/admin',
  [ROLES.COORDINADOR]: '/semfa/coordinador',
  [ROLES.JURADO]: '/jurado',
};

export const HOME_PATH_POR_DEFECTO = '/semfa/admin';

/**
 * Traduce el `LoginResponse` del backend a la forma que consume `useAuthStore`.
 */
function mapearLogin(data: BackendLoginResponse): AuthApi.LoginResult {
  return {
    accessToken: data.token ?? '',
    idUsuario: data.idUsuario,
    nombreCompleto: data.nombreCompleto,
    refreshToken: null,
    roles: data.rol ? [data.rol] : [],
    username: data.username,
  };
}

/**
 * Iniciar sesión contra `POST /api/auth/login`.
 * Responde 200 con el token, 401 con credenciales inválidas y 403 si el
 * usuario está bloqueado (`Usuario.estado = 'X'`).
 */
export async function loginApi(data: AuthApi.LoginParams) {
  const respuesta = await requestClient.post<BackendLoginResponse>(
    '/auth/login',
    data,
  );
  return mapearLogin(respuesta);
}

/**
 * Cerrar sesión. El backend es stateless: responde 200 y el cliente descarta
 * el token local.
 */
export async function logoutApi() {
  return baseRequestClient.post('/auth/logout');
}

/**
 * Ruta de inicio correspondiente al rol del usuario.
 */
export function homePathPorRol(rol: string | undefined) {
  return (rol && HOME_PATH_POR_ROL[rol]) || HOME_PATH_POR_DEFECTO;
}
