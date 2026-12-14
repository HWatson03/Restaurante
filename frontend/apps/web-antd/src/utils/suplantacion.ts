/**
 * Respaldo de la sesión del jefe del sistema mientras entra como otro usuario.
 * Vive en sessionStorage: sobrevive a recargas de la pestaña, pero no a cerrarla.
 */
export const CLAVE_RESPALDO_JEFE = 'restaurante.respaldoJefe';

export interface RespaldoJefe {
  accessToken: string;
  nombre: string;
  refreshToken: string;
}

/** Lee el respaldo guardado; devuelve null si no existe o está dañado. */
export function leerRespaldo(crudo: null | string): null | RespaldoJefe {
  if (!crudo) return null;
  try {
    const dato = JSON.parse(crudo) as Partial<RespaldoJefe>;
    if (
      typeof dato.accessToken === 'string' &&
      typeof dato.refreshToken === 'string' &&
      typeof dato.nombre === 'string'
    ) {
      return {
        accessToken: dato.accessToken,
        nombre: dato.nombre,
        refreshToken: dato.refreshToken,
      };
    }
    return null;
  } catch {
    return null;
  }
}
