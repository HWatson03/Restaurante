import { beforeEach, describe, expect, it } from 'vitest';

import {
  esCaidaDelServidor,
  esperaEntreVerificaciones,
  estadoServicio,
  marcarCaido,
  marcarOperativo,
} from '#/utils/disponibilidad';

describe('esCaidaDelServidor', () => {
  it('considera caída un error de red sin respuesta', () => {
    expect(esCaidaDelServidor({ message: 'Network Error' })).toBe(true);
  });

  it('considera caída los estados de puerta de enlace', () => {
    for (const status of [502, 503, 504]) {
      expect(esCaidaDelServidor({ response: { status } })).toBe(true);
    }
  });

  it('no considera caída los errores de la operación', () => {
    for (const status of [400, 401, 403, 404, 409, 500]) {
      expect(esCaidaDelServidor({ response: { status } })).toBe(false);
    }
  });

  it('no considera caída una petición cancelada por la aplicación', () => {
    expect(esCaidaDelServidor({ code: 'ERR_CANCELED' })).toBe(false);
  });
});

describe('estado del servicio', () => {
  beforeEach(() => marcarOperativo());

  it('se marca caído una sola vez aunque fallen varias peticiones', () => {
    marcarCaido();
    const primeraFecha = estadoServicio.desde;
    marcarCaido();
    marcarCaido();
    expect(estadoServicio.caido).toBe(true);
    expect(estadoServicio.desde).toBe(primeraFecha);
    expect(estadoServicio.intentosFallidos).toBe(3);
  });

  it('vuelve a operativo y limpia los contadores', () => {
    marcarCaido();
    marcarOperativo();
    expect(estadoServicio.caido).toBe(false);
    expect(estadoServicio.desde).toBeNull();
    expect(estadoServicio.intentosFallidos).toBe(0);
  });

  it('espera más entre verificaciones sin pasar de 30 segundos', () => {
    expect(esperaEntreVerificaciones(1)).toBeLessThan(esperaEntreVerificaciones(3));
    expect(esperaEntreVerificaciones(100)).toBe(30_000);
  });
});
