import { describe, expect, it } from 'vitest';

import { describirError } from '#/utils/errores';

function errorHttp(status: number, datos: Record<string, unknown>) {
  return { config: { url: '/v1/x' }, response: { data: datos, status } };
}

describe('describirError', () => {
  it('usa el detail del ProblemDetail del backend', () => {
    const res = describirError(
      errorHttp(403, { detail: 'Permiso insuficiente', status: 403, title: 'Error de solicitud' }),
    );
    expect(res).toEqual({ mensaje: 'Permiso insuficiente', titulo: 'Sin permiso' });
  });

  it('prioriza el primer error de campo en validaciones', () => {
    const res = describirError(
      errorHttp(400, {
        detail: 'Uno o más campos no son válidos',
        fieldErrors: { nombre: 'El nombre es obligatorio' },
      }),
    );
    expect(res.mensaje).toBe('El nombre es obligatorio');
    expect(res.titulo).toBe('Datos no válidos');
  });

  it('informa falta de conexión cuando no hay respuesta', () => {
    expect(describirError({ message: 'Network Error' })).toEqual({
      mensaje: 'No hay conexión con el servidor.',
      titulo: 'Sin conexión',
    });
  });

  it('usa un título de servidor para errores 5xx', () => {
    expect(describirError(errorHttp(500, {})).titulo).toBe('Error del servidor');
  });
});
