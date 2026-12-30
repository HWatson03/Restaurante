import type { Componente, Existencia, Pendiente } from '#/api/restaurante/cocina';

import { describe, expect, it } from 'vitest';

import { agruparExistencias, agruparPedidos, agruparTandas, disponibilidad, fichaReserva, rendimiento, resumirExistencias } from '#/utils/cocina';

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
  it('suma tandas por producto y tamaño sin mezclar presas con el mismo nombre', () => {
    const datos = [
      { ...lote(1, 3, 'Grande'), id_tanda: 1, reservadas: 1 },
      { ...lote(1, 4, 'Grande', null), id_tanda: 2, reservadas: 2 },
      { ...lote(1, 1, 'Pequeña'), reservadas: 0 },
      { ...lote(2, 8, 'Grande'), reservadas: 0 },
    ];
    const grupos = agruparExistencias(datos);
    expect(grupos).toHaveLength(3);
    expect(grupos.find(g => g.listas === 3)).toMatchObject({
      apartadas: 3, listas: 3, preparando: 4, tamano: 'Grande',
    });
    expect(grupos.find(g => g.tamano === 'Pequeña')).toMatchObject({ listas: 1, preparando: 0 });
    expect(datos[0]?.libres).toBe(3);
  });
  it('separa las cantidades pendientes de verificar sin ocultar sus reservas', () => {
    const datos = [
      { ...lote(1, 3), reservadas: 1 },
      { ...lote(1, 9), reservadas: 2, revisar: true },
      { ...lote(1, 4, '', null), reservadas: 0, revisar: true },
    ];
    expect(resumirExistencias(datos)).toEqual({
      apartadas: 3, listas: 3, porVerificar: 15, preparando: 0, revisiones: 2,
    });
    expect(agruparExistencias(datos)[0]).toMatchObject({ listas: 3, porVerificar: 15 });
  });
  it('conserva un aviso de revisión aunque el saldo esperado sea cero', () => {
    const datos = [{ ...lote(1, 0), reservadas: 0, revisar: true }];
    expect(resumirExistencias(datos)).toMatchObject({ porVerificar: 0, revisiones: 1 });
    expect(agruparTandas(datos)[0]?.agotada).toBe(false);
  });
  it('solo pliega como agotadas las tandas sin piezas, reservas ni revisiones', () => {
    const datos = [
      { ...lote(1, 0), id_tanda: 1, reservadas: 0 },
      { ...lote(2, 0), id_tanda: 1, reservadas: 0 },
      { ...lote(1, 0), id_tanda: 2, reservadas: 1 },
      { ...lote(1, 2, '', null), id_tanda: 3, reservadas: 0 },
    ];
    const tandas = agruparTandas(datos);
    expect(tandas.map(t => t.agotada)).toEqual([true, false, false]);
    expect(tandas[0]?.filas).toHaveLength(2);
    expect(tandas[1]?.resumen.apartadas).toBe(1);
    expect(tandas[2]?.resumen.preparando).toBe(2);
  });
  it('mantiene separadas las piezas sin clasificar y no inventa stock sin registros', () => {
    const grupos = agruparExistencias([lote(1, 2), lote(1, 3, 'Grande')]);
    expect(grupos).toHaveLength(2);
    expect(grupos.find(g => !g.tamano)?.listas).toBe(2);
    expect(agruparTandas([])).toEqual([]);
    expect(agruparExistencias([])).toEqual([]);
    expect(resumirExistencias([])).toEqual({
      apartadas: 0, listas: 0, porVerificar: 0, preparando: 0, revisiones: 0,
    });
  });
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
