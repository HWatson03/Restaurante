/**
 * Traduce un error de Axios (respuesta `ProblemDetail` del backend) en un
 * título y un mensaje para el usuario.
 */

const TITULO_POR_ESTADO: Record<number, string> = {
  400: 'Datos no válidos',
  401: 'Sesión no válida',
  403: 'Sin permiso',
  404: 'No encontrado',
  409: 'Conflicto',
  422: 'Datos no válidos',
};

export interface DescripcionError {
  mensaje: string;
  titulo: string;
}

export function describirError(
  error: any,
  respaldo = 'La operación no pudo completarse',
): DescripcionError {
  const estado: number | undefined = error?.response?.status;
  const datos = error?.response?.data ?? {};

  if (!error?.response) {
    return {
      mensaje: 'No hay conexión con el servidor.',
      titulo: 'Sin conexión',
    };
  }

  const camposInvalidos = datos.fieldErrors
    ? Object.values(datos.fieldErrors as Record<string, string>)
    : [];
  const mensaje: string =
    camposInvalidos[0] ?? datos.detail ?? datos.title ?? respaldo;

  let titulo = 'No se pudo completar la operación';
  if (estado && TITULO_POR_ESTADO[estado]) {
    titulo = TITULO_POR_ESTADO[estado];
  } else if (estado && estado >= 500) {
    titulo = 'Error del servidor';
  }
  return { mensaje, titulo };
}
