import { describe, expect, it } from 'vitest';

import { paginasSiguientes } from './paginacion';

describe('paginasSiguientes', () => {
  it('devuelve las páginas pendientes desde la página actual', () => {
    expect(paginasSiguientes(0, 3)).toEqual([1, 2]);
  });

  it('devuelve una lista vacía cuando no quedan páginas', () => {
    expect(paginasSiguientes(2, 3)).toEqual([]);
    expect(paginasSiguientes(0, 0)).toEqual([]);
  });
});
