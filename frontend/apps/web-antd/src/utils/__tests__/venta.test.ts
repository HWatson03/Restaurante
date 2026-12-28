import { describe, expect, it } from 'vitest';

import { agruparVariantes, calcularCobro, nombreVariante } from '#/utils/venta';

describe('Cobro en centavos', () => {
  it('calcula cambio y señala faltantes', () => {
    expect(calcularCobro(65, 'EFECTIVO', null, 100).cambio).toBe(35);
    expect(calcularCobro(65, 'EFECTIVO', null, 60).valido).toBe(false);
    expect(calcularCobro(65, 'EFECTIVO', null, null).valido).toBe(false);
    expect(calcularCobro(65, 'EFECTIVO', null, 65).cambio).toBe(0);
  });
  it('descuenta solo la parte en efectivo del dinero recibido', () => {
    expect(calcularCobro(30.3, 'MIXTO', 20.1, 50)).toEqual({
      cambio: 39.8, efectivo: 10.2, qr: 20.1, valido: true,
    });
    expect(calcularCobro(30, 'MIXTO', 30, 0).valido).toBe(false);
    expect(calcularCobro(30, 'MIXTO', 0, 30).valido).toBe(false);
  });
  it('QR puro no necesita efectivo', () => {
    expect(calcularCobro(20, 'QR', null, null)).toEqual({
      cambio: 0, efectivo: 0, qr: 20, valido: true,
    });
  });
});

it('agrupa por tamaño y conserva el precio y disponibilidad de cada presa', () => {
  const variantes = [
    { activa: true, nombre: nombreVariante('Pecho', ' Grande '), precio: 30 },
    { activa: true, agotado: true, nombre: 'Ala · Grande', precio: 20 },
    { activa: true, nombre: nombreVariante('Pierna', ''), precio: 22 },
    { activa: false, nombre: 'Otra' },
  ];
  const grupos = agruparVariantes(variantes);
  expect(grupos.map((g) => g.tamano)).toEqual(['Grande', '']);
  expect(grupos[0]?.opciones[1]).toEqual({ etiqueta: 'Ala', variante: variantes[1] });
  expect(grupos[0]?.opciones[0]?.variante.precio).toBe(30);
});
