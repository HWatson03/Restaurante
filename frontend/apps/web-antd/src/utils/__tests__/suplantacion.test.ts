import { describe, expect, it } from 'vitest';

import { leerRespaldo } from '#/utils/suplantacion';

describe('leerRespaldo', () => {
  it('devuelve el respaldo guardado', () => {
    const crudo = JSON.stringify({ accessToken: 'a', nombre: 'jefe', refreshToken: 'r' });
    expect(leerRespaldo(crudo)).toEqual({ accessToken: 'a', nombre: 'jefe', refreshToken: 'r' });
  });

  it('devuelve null sin respaldo', () => {
    expect(leerRespaldo(null)).toBeNull();
  });

  it('devuelve null si el contenido está dañado o incompleto', () => {
    expect(leerRespaldo('no es json')).toBeNull();
    expect(leerRespaldo(JSON.stringify({ accessToken: 'a' }))).toBeNull();
  });
});
