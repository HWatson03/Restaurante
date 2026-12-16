import { describe, expect, it } from 'vitest';

import {
  diferenciaCierre,
  hayDiferencia,
  redondear,
  validarCierre,
  validarGasto,
  validarRetiro,
} from '#/utils/caja';

describe('diferenciaCierre', () => {
  it('es positiva cuando sobra efectivo y negativa cuando falta', () => {
    expect(diferenciaCierre(100, 105)).toBe(5);
    expect(diferenciaCierre(100, 97.5)).toBe(-2.5);
  });

  it('no arrastra errores binarios de punto flotante', () => {
    // 0.1 + 0.2 - 0.3 da 5.5e-17 en binario; debe contar como cero.
    expect(diferenciaCierre(0.3, 0.1 + 0.2)).toBe(0);
    expect(hayDiferencia(diferenciaCierre(0.3, 0.1 + 0.2))).toBe(false);
  });

  it('redondea a centavos', () => {
    expect(redondear(1.005 + 1e-9)).toBe(1.01);
    expect(redondear(2.345)).toBe(2.35);
  });
});

describe('validarCierre', () => {
  it('exige motivo cuando el contado no coincide con el esperado', () => {
    const msg = validarCierre({ contado: 90, esperado: 100, motivo: '' });
    expect(msg).toContain('falta');
    expect(msg).toContain('motivo');
  });

  it('acepta el cierre sin motivo cuando cuadra', () => {
    expect(validarCierre({ contado: 100, esperado: 100, motivo: '' })).toBeNull();
  });

  it('acepta el cierre con diferencia si hay motivo', () => {
    expect(validarCierre({ contado: 101, esperado: 100, motivo: 'Vuelto mal dado' })).toBeNull();
  });

  it('rechaza un contado vacío o negativo', () => {
    expect(validarCierre({ contado: Number.NaN, esperado: 100, motivo: '' })).not.toBeNull();
    expect(validarCierre({ contado: -1, esperado: 100, motivo: '' })).not.toBeNull();
  });
});

describe('validarRetiro', () => {
  it('no permite retirar más de lo disponible', () => {
    expect(validarRetiro({ disponible: 200, monto: 250 })).toContain('supera');
  });

  it('permite retirar exactamente lo disponible', () => {
    expect(validarRetiro({ disponible: 200, monto: 200 })).toBeNull();
  });

  it('exige monto mayor a cero', () => {
    expect(validarRetiro({ disponible: 200, monto: 0 })).not.toBeNull();
  });
});

describe('validarGasto', () => {
  it('valida contra el disponible solo si el pago es en efectivo', () => {
    expect(validarGasto({ disponible: 50, metodo: 'EFECTIVO', monto: 80 })).not.toBeNull();
    expect(validarGasto({ disponible: 50, metodo: 'OTRO', monto: 80 })).toBeNull();
  });
});
