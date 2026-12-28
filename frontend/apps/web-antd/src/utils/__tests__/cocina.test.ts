import type { Componente, Existencia, Pendiente } from '#/api/restaurante/cocina';

import { describe, expect, it } from 'vitest';

import { agruparPedidos, disponibilidad, fichaReserva, rendimiento } from '#/utils/cocina';

const pieza = (id: number, cantidad: number, tamano = ''): Componente => ({
  cantidad, id_producto: id, id_variante_producto: 1, nombre: 'Presa', tamano,
});
const lote = (id: number, libres: number, tamano = '', lista: null | string = 'hoy'): Existencia => ({
  estimada: null, id_pieza: id, id_producto: id, id_tanda: 1, inicio: 'hoy', libres, lista, nombre: 'Presa', reservadas: 2, revisar: false, tamano,
});
const fila: Pendiente = {
  canal: 'SALON', cantidad: 2, creado: 'hoy', id_despacho: 4, id_producto: 1, id_tanda: 2,
  id_venta: null, lista: null, nombre: 'Ala', nombre_referencia: '', numero_orden: null, para_llevar: true, tamano: '',
};

describe('Cocina en vivo', () => {
  it('multiplica únicamente los rendimientos configurados para el despiece elegido', () => {
    const plantilla = [{ cantidad: 2, id_producto: 5, nombre: 'Milanesa', origen: 1 }];
    expect(rendimiento(plantilla, 3)).toEqual([{ cantidad: 6, idProducto: 5, tamano: '' }]);
    expect(plantilla[0]?.cantidad).toBe(2);
  });
  it('limita combos según la presa más escasa y separa piezas listas', () => {
    const datos = [lote(1, 5), lote(2, 1), lote(2, 5, '', null)];
    expect(disponibilidad([pieza(1,2),pieza(2,1)], datos, 1)).toEqual({ espera: 1, listas: 1 });
  });
  it('no cuenta dos veces una pieza sin clasificar ni ofrece sobrantes sin verificar', () => {
    const receta = [pieza(1,1,'Grande'),pieza(1,1,'Pequeña')];
    const datos = [lote(1,1), {...lote(1,6),revisar:true}];
    expect(disponibilidad(receta, datos, 1)?.listas).toBe(0);
    expect(disponibilidad(receta, [...datos,lote(1,1,'Grande')], 1)?.listas).toBe(1);
  });
  it('conserva la venta de productos ajenos a cocina', () => {
    expect(disponibilidad([],[],9)).toBeNull();
  });
  it('requiere todas las tandas para declarar listo un pedido', () => {
    const lista = {...fila, id_tanda: 9, lista: 'ahora'};
    expect(agruparPedidos([fila,lista])[0]?.listo).toBe(false);
    expect(agruparPedidos([lista])[0]?.listo).toBe(true);
  });
  it('la reserva identifica al cliente o deja espacio para escribir', () => {
    expect(fichaReserva([fila])).toContain('........');
    const ficha = fichaReserva([{...fila,nombre_referencia:'López'}]);
    expect(ficha).toContain('López');
    expect(ficha).toContain('PARA LLEVAR');
    expect(ficha).toContain('PENDIENTE DE PAGO');
  });
});
