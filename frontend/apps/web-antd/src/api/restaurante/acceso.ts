/**
 * Autenticación y administración de accesos.
 * Backend: `AuthController` (`/api/v1/auth`) y `AccesoController` (`/api/v1/acceso`).
 */
import { patch, requestClient } from '#/api/request';

/* ---------- Autenticación ---------- */

/** `AutenticacionService.TokenRespuesta` */
export interface TokenRespuesta {
  accessToken: string;
  debeCambiarPassword: boolean;
  expiresIn: number;
  idSucursal: null | number;
  refreshToken: string;
  tokenType: string;
}

export interface EstadoInicial {
  disponible: boolean;
}

export const login = (nombreUsuario: string, password: string) =>
  requestClient.post<TokenRespuesta>('/v1/auth/login', {
    nombreUsuario,
    password,
  });

export const estadoAdministradorInicial = () =>
  requestClient.get<EstadoInicial>('/v1/auth/initial-admin/status');

export const crearAdministradorInicial = (body: {
  nombreSucursal: string;
  nombreUsuario: string;
  password: string;
  persona: PersonaDatos;
}) => requestClient.post<TokenRespuesta>('/v1/auth/initial-admin', body);

export const logout = () => requestClient.post<unknown>('/v1/auth/logout');

export interface TokenSesion {
  accessToken: string;
  debeCambiarPassword: boolean;
  refreshToken: string;
}

/** Solo jefe del sistema: entra como otro usuario sin contraseña. */
export const suplantarUsuario = (idUsuario: number, idSucursal: number) =>
  requestClient.post<TokenSesion>('/v1/auth/suplantacion', {
    idSucursal,
    idUsuario,
  });

/** Renueva los tokens con el refresh token (rota el refresh). */
export const renovarSesion = (refreshToken: string) =>
  requestClient.post<TokenSesion>('/v1/auth/refresh', { refreshToken });

export const cambiarPassword = (
  passwordActual: string,
  passwordNueva: string,
) =>
  requestClient.post<unknown>('/v1/auth/password', {
    passwordActual,
    passwordNueva,
  });

/* ---------- Identidad y permisos ---------- */

/** `AccesoController.Identidad`: sucursal activa y permisos efectivos del token. */
export interface Identidad {
  idSucursal: number;
  idUsuario: number;
  nombreUsuario: string;
  permisos: string[];
}

export const yo = () => requestClient.get<Identidad>('/v1/acceso/yo');

export interface PermisoVista {
  codigo: string;
  descripcion: string;
  modulo: string;
  nombre: string;
}

export const catalogoPermisos = () =>
  requestClient.get<PermisoVista[]>('/v1/acceso/catalogo-permisos');

/* ---------- Personas y usuarios ---------- */

/** `acceso/PersonaDatos.java` */
export interface PersonaDatos {
  ci: string;
  direccion?: string;
  email?: string;
  fecNacimiento?: string;
  materno?: string;
  nombres: string;
  paterno?: string;
  telefono?: string;
  tipoSexo?: string;
}

export interface PersonaRespuesta extends PersonaDatos {
  idPersona: number;
}

export interface UsuarioRespuesta {
  activo: boolean;
  idUsuario: number;
  nombreCompleto: string;
  nombreUsuario: string;
  persona: PersonaRespuesta;
}

/** `PaginacionApi<T>` */
export interface Pagina<T> {
  contenido: T[];
  pagina: number;
  primera: boolean;
  tamano: number;
  totalElementos: number;
  totalPaginas: number;
  ultima: boolean;
}

export interface AsignacionSucursal {
  activa: boolean;
  idRol: number;
  idSucursal: number;
  nombreRol: string;
  nombreSucursal: string;
  operativa: boolean;
}

export interface PermisoEfectivo {
  codigo: string;
  concedidoPorRol: boolean;
  descripcion: string;
  efectivo: boolean;
  excepcion: null | string;
  modulo: string;
  nombre: string;
  origen: string;
}

export interface DetallePermisosUsuario {
  idRol: number;
  idSucursal: number;
  idUsuario: number;
  nombreRol: string;
  permisos: PermisoEfectivo[];
}

export interface CrearUsuarioBody {
  idRol: number;
  idSucursal: number;
  nombreUsuario: string;
  passwordTemporal: string;
  persona?: PersonaDatos;
  idPersona?: number;
}

export const listarUsuarios = (params: {
  activo: boolean;
  pagina: number;
  tamano: number;
}) =>
  requestClient.get<Pagina<UsuarioRespuesta>>('/v1/acceso/usuarios', {
    params,
  });

export const crearUsuario = (body: CrearUsuarioBody) =>
  requestClient.post<UsuarioRespuesta>('/v1/acceso/usuarios', body);

export const cambiarEstadoUsuario = (idUsuario: number, activo: boolean) =>
  patch<unknown>(`/v1/acceso/usuarios/${idUsuario}/activo`, {
    activo,
  });

export const restablecerPasswordUsuario = (
  idUsuario: number,
  passwordTemporal: string,
) =>
  patch<unknown>(`/v1/acceso/usuarios/${idUsuario}/password-temporal`, {
    passwordTemporal,
  });

export const asignacionesUsuario = (idUsuario: number) =>
  requestClient.get<AsignacionSucursal[]>(
    `/v1/acceso/usuarios/${idUsuario}/sucursales`,
  );

export const agregarSucursalUsuario = (
  idUsuario: number,
  idSucursal: number,
  idRol: number,
) =>
  requestClient.post<unknown>(`/v1/acceso/usuarios/${idUsuario}/sucursales`, {
    idRol,
    idSucursal,
  });

export const cambiarRolSucursal = (
  idUsuario: number,
  idSucursal: number,
  idRol: number,
) =>
  patch<unknown>(
    `/v1/acceso/usuarios/${idUsuario}/sucursales/${idSucursal}/rol`,
    {
      idRol,
    },
  );

export const quitarSucursalUsuario = (idUsuario: number, idSucursal: number) =>
  requestClient.delete<unknown>(
    `/v1/acceso/usuarios/${idUsuario}/sucursales/${idSucursal}`,
  );

export const marcarSucursalOperativa = (
  idUsuario: number,
  idSucursal: number,
) =>
  patch<unknown>(
    `/v1/acceso/usuarios/${idUsuario}/sucursales/${idSucursal}/operativa`,
  );

/**
 * `efecto` de una excepción por sucursal (`AdministracionAccesoService.cambiarExcepcion`).
 * `HEREDAR` quita la excepción y vuelve a lo que concede el rol.
 */
export type EfectoExcepcion = 'DENEGAR' | 'HEREDAR' | 'PERMITIR';

export const cambiarExcepcion = (
  idUsuario: number,
  idSucursal: number,
  permiso: string,
  efecto: EfectoExcepcion,
) =>
  patch<unknown>(
    `/v1/acceso/usuarios/${idUsuario}/sucursales/${idSucursal}/excepciones`,
    undefined,
    { params: { efecto, permiso } },
  );

export const permisosUsuarioEnSucursal = (
  idUsuario: number,
  idSucursal: number,
) =>
  requestClient.get<DetallePermisosUsuario>(
    `/v1/acceso/usuarios/${idUsuario}/sucursales/${idSucursal}/permisos`,
  );

/* ---------- Roles ---------- */

export interface RolRespuesta {
  descripcion: null | string;
  idRol: number;
  nombre: string;
  permisos: string[];
  protegido: boolean;
}

export const listarRoles = () =>
  requestClient.get<RolRespuesta[]>('/v1/acceso/roles');

export const crearRol = (body: {
  descripcion?: string;
  nombre: string;
  permisos: string[];
}) => requestClient.post<RolRespuesta>('/v1/acceso/roles', body);

export const editarDatosRol = (
  idRol: number,
  body: { descripcion?: string; nombre: string },
) => patch<unknown>(`/v1/acceso/roles/${idRol}/datos`, body);

export const reemplazarPermisosRol = (idRol: number, permisos: string[]) =>
  patch<unknown>(`/v1/acceso/roles/${idRol}/permisos`, { permisos });

export const desactivarRol = (idRol: number) =>
  requestClient.delete<unknown>(`/v1/acceso/roles/${idRol}`);

/* ---------- Sucursales ---------- */

export interface SucursalRespuesta {
  activa: boolean;
  idSucursal: number;
  nombre: string;
}

export const listarSucursales = () =>
  requestClient.get<SucursalRespuesta[]>('/v1/acceso/sucursales');

export const crearSucursal = (nombre: string) =>
  requestClient.post<SucursalRespuesta>('/v1/acceso/sucursales', { nombre });
