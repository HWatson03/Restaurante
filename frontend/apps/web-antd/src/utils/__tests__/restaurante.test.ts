import { describe, expect, it } from 'vitest';

import { etiquetaEstado, formatearCantidad, formatearMonto, intentar, requerir } from '#/utils/restaurante';

describe('formatearMonto', () => {
  it('formatea bolivianos con dos decimales', () => {
    expect(formatearMonto(12.5)).toMatch(/^Bs 12,50$|^Bs 12\.50$/);
  });

  it('muestra guion cuando no hay valor', () => {
    expect(formatearMonto(null)).toBe('—');
    expect(formatearMonto(undefined)).toBe('—');
    expect(formatearMonto('no es número')).toBe('—');
  });
});

describe('formatearCantidad', () => {
  it('no muestra ceros sobrantes', () => {
    expect(formatearCantidad(2)).toBe('2');
    expect(formatearCantidad('0.5')).toMatch(/^0[.,]5$/);
  });
});

describe('etiquetaEstado', () => {
  it('traduce estados conocidos y deja pasar los desconocidos', () => {
    expect(etiquetaEstado('ABIERTA')).toBe('Abierta');
    expect(etiquetaEstado('PENDIENTE_X')).toBe('PENDIENTE_X');
    expect(etiquetaEstado(null)).toBe('—');
  });
});

describe('requerir', () => {
  it('devuelve el valor cuando existe, incluido 0', () => {
    expect(requerir(0)).toBe(0);
    expect(requerir('a')).toBe('a');
  });

  it('lanza error con el nombre del valor ausente', () => {
    expect(() => requerir(null, 'sucursal')).toThrow('Falta sucursal');
    expect(() => requerir(undefined)).toThrow('Falta valor');
  });
});

describe('intentar', () => {
  it('devuelve el resultado si la operación funciona', async () => {
    expect(await intentar(async () => 7)).toBe(7);
  });

  it('devuelve undefined si la operación falla, sin propagar el error', async () => {
    expect(
      await intentar(async () => {
        throw new Error('fallo');
      }),
    ).toBeUndefined();
  });
});
