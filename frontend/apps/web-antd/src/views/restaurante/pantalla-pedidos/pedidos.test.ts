import { expect, it } from 'vitest';

import { paginar, separarOrdenes } from './pedidos';

it('muestra solo números vigentes sin repetir órdenes ni incluir datos privados', () => {
  const panel = {
    idSucursal: 1,
    ordenes: [
      { estado: 'PREPARANDO', numero: 7 },
      { estado: 'PREPARANDO', numero: 9 },
      { estado: 'LISTO', nombre: 'Privado', numero: 7 },
      { estado: 'LISTO', numero: -1 },
    ],
  } as const;
  expect(separarOrdenes(panel, 1)).toEqual({ listos: [7], preparando: [9] });
  expect(separarOrdenes(panel, 2)).toEqual({ listos: [], preparando: [] });
  expect(separarOrdenes(null, 1)).toEqual({ listos: [], preparando: [] });
  expect(separarOrdenes({ idSucursal: 1, ordenes: [] }, 1).listos).toEqual([]);
});

it('rota por todas las órdenes y se adapta al reducirse la cola', () => {
  const cola = [1, 2, 3, 4, 5, 6, 7];
  expect(paginar(cola, 1)).toEqual({ pagina: 2, paginas: 2, visibles: [7] });
  expect(paginar(cola, 2)).toEqual(paginar(cola, 0));
  expect(paginar([3], 1).visibles).toEqual([3]);
  expect(paginar([], 0).visibles).toEqual([]);
});
