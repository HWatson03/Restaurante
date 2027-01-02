import type { Componente, Existencia } from '#/api/restaurante/cocina';

import { describe, expect, it } from 'vitest';

import { disponibilidad, existenciasConCarrito } from '#/utils/cocina';

function crearExistencia(parcial: Partial<Existencia>): Existencia {
  return {
    id_pieza: 1,
    id_producto: 10,
    id_tanda: 1,
    libres: 0,
    lista: true,
    nombre: 'Pecho',
    reservadas: 0,
    revisar: false,
    tamano: 'Grande',
    ...parcial,
  };
}

describe('existenciasConCarrito', () => {
  const componentes: Componente[] = [
    { cantidad: 1, id_producto: 10, id_variante_producto: 101, tamano: 'Grande' },
    { cantidad: 1, id_producto: 10, id_variante_producto: 102, tamano: 'Grande' },
  ];

  it('impide que dos platos que compiten por la última pieza prometan disponibilidad ambos', () => {
    const existencias = [crearExistencia({ libres: 1 })];
    const proyectadas = existenciasConCarrito(componentes, existencias, [
      { cantidad: 1, idVariante: 101 },
    ]);

    expect(disponibilidad(componentes, proyectadas, 102)).toEqual({
      espera: 0,
      listas: 0,
    });
    // No muta el arreglo original
    expect(existencias[0]?.libres).toBe(1);
  });

  it('restaura la disponibilidad cuando se quita la línea del carrito', () => {
    const existencias = [crearExistencia({ libres: 1 })];
    const proyectadas = existenciasConCarrito(componentes, existencias, []);

    expect(disponibilidad(componentes, proyectadas, 102)).toEqual({
      espera: 0,
      listas: 1,
    });
  });

  it('descuenta primero piezas listas del tamaño exacto y luego en espera', () => {
    const existencias = [
      crearExistencia({ id_pieza: 1, libres: 1, lista: true, tamano: 'Grande' }),
      crearExistencia({ id_pieza: 2, libres: 2, lista: false, tamano: 'Grande' }),
    ];
    const proyectadas = existenciasConCarrito(componentes, existencias, [
      { cantidad: 2, idVariante: 101 },
    ]);

    expect(disponibilidad(componentes, proyectadas, 102)).toEqual({
      espera: 1,
      listas: 0,
    });
  });

  it('ignora filas marcadas para revisión', () => {
    const existencias = [
      crearExistencia({ id_pieza: 1, libres: 5, lista: true, revisar: true }),
    ];
    const proyectadas = existenciasConCarrito(componentes, existencias, [
      { cantidad: 1, idVariante: 101 },
    ]);

    expect(disponibilidad(componentes, proyectadas, 102)).toEqual({
      espera: 0,
      listas: 0,
    });
  });
});
