import { describe, expect, it } from 'vitest';

import { decimalesDe, validarComponentes } from '#/utils/recetas';

describe('decimalesDe', () => {
  it('cuenta decimales escritos', () => {
    expect(decimalesDe(2)).toBe(0);
    expect(decimalesDe(0.25)).toBe(2);
    expect(decimalesDe(0.000001)).toBe(6);
  });
});

describe('validarComponentes', () => {
  it('acepta una receta válida', () => {
    expect(
      validarComponentes([
        { cantidad: 0.12, idProductoInsumo: 1 },
        { cantidad: 2, idProductoInsumo: 2 },
      ]),
    ).toBeNull();
  });

  it('exige al menos un insumo', () => {
    expect(validarComponentes([])).not.toBeNull();
  });

  it('exige insumo y cantidad en cada fila', () => {
    expect(validarComponentes([{ cantidad: 1, idProductoInsumo: undefined }])).toContain('insumo');
    expect(validarComponentes([{ cantidad: undefined, idProductoInsumo: 1 }])).toContain('cantidad');
  });

  it('rechaza cantidades cero o negativas', () => {
    expect(validarComponentes([{ cantidad: 0, idProductoInsumo: 1 }])).toContain('mayor a cero');
    expect(validarComponentes([{ cantidad: -1, idProductoInsumo: 1 }])).toContain('mayor a cero');
  });

  it('rechaza más de seis decimales', () => {
    expect(validarComponentes([{ cantidad: 0.0000001, idProductoInsumo: 1 }])).toContain('6 decimales');
  });

  it('rechaza insumos repetidos', () => {
    expect(
      validarComponentes([
        { cantidad: 1, idProductoInsumo: 7 },
        { cantidad: 2, idProductoInsumo: 7 },
      ]),
    ).toContain('repetido');
  });
});
