import { requestClient } from '#/api/request';

/**
 * `api/dto/UsuarioResponse.java`.
 *
 * La contraseña nunca viaja en ninguna dirección: el backend la mantiene en
 * `Usuario.password` con `@JsonIgnore` y expone solo estos campos.
 *
 * - `estado` es el char de estado: `A` activo, `X` bloqueado.
 * - `rol` es el rol vigente principal; `roles` los trae todos, por si una
 *   cuenta tuviera más de uno.
 */
export interface Usuario {
  ci: null | string;
  email: null | string;
  estado: null | string;
  idPersona: null | number;
  idUsuario: number;
  nombreCompleto: null | string;
  rol: null | string;
  roles: null | string[];
  usuario: string;
}

/**
 * `api/dto/RolResponse.java` — roles asignables, para el desplegable.
 *
 * No se llama `Rol` a propósito: `core/auth.ts` ya exporta ese nombre para el
 * otro concepto, la unión de roles canónicos que emite el login
 * (`'ADMIN' | 'COORDINADOR' | 'JURADO'`). Aquí es la fila de la tabla `rol`.
 */
export interface RolDisponible {
  descripcion: null | string;
  idRol: number;
  nombre: string;
}

/**
 * Cuerpo de alta/edición. El id viaja en la URL del `PUT`, nunca aquí.
 *
 * `contrasena` es obligatoria en el alta y opcional al editar: si llega vacía el
 * backend conserva la actual, así que el formulario la deja en blanco.
 *
 * `bloqueado` es la única palanca sobre el char `_estado`: el backend lo deduce
 * siempre del rol (A/J/C) porque el login legacy lo lee para redirigir. Enviar
 * un char libre dejaba cuentas con rol de jurado y `_estado = 'A'`, que el login
 * JWT y el legacy interpretaban distinto.
 */
export interface UsuarioForm {
  bloqueado?: boolean;
  contrasena?: string;
  idPersona?: number;
  rol: string;
  usuario: string;
}

/** `GET /api/usuarios` — lista todas las cuentas con su persona y su rol. */
export async function listarUsuarios() {
  return requestClient.get<Usuario[]>('/usuarios');
}

/** `GET /api/usuarios/{id}` */
export async function obtenerUsuario(id: number) {
  return requestClient.get<Usuario>(`/usuarios/${id}`);
}

/**
 * `GET /api/usuarios/roles` — roles no dados de baja. El backend devuelve 400 si
 * `rol` no existe, si el nombre de usuario ya está en uso o si la persona ya
 * tiene cuenta.
 */
export async function listarRoles() {
  return requestClient.get<RolDisponible[]>('/usuarios/roles');
}

/** `POST /api/usuarios` — la contraseña se guarda codificada con BCrypt. */
export async function crearUsuario(data: UsuarioForm) {
  return requestClient.post<Usuario>('/usuarios', data);
}

/** `PUT /api/usuarios/{id}` */
export async function actualizarUsuario(id: number, data: UsuarioForm) {
  return requestClient.put<Usuario>(`/usuarios/${id}`, data);
}

/**
 * `DELETE /api/usuarios/{id}` — borrado lógico (`estado = 'X'`). El backend
 * responde 400 si se intenta bloquear la propia cuenta.
 */
export async function eliminarUsuario(id: number) {
  return requestClient.delete<void>(`/usuarios/${id}`);
}
