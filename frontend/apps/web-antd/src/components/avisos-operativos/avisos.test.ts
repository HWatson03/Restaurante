import type { AvisoOperativo } from './avisos';

import { expect, it } from 'vitest';

import { agruparAvisos } from './avisos';
import { detectarAltas } from './sonido';

const aviso: AvisoOperativo = {
  detalle: 'Revisar existencias',
  idSucursal: 1,
  objeto: '12',
  prioridad: 'normal',
  tipo: 'stock',
  titulo: 'Bebidas',
  version: 1,
};

it('muestra la última versión por tipo y objeto, con prioridad y sucursal', () => {
  const urgente = { ...aviso, prioridad: 'alta', version: 2 } as const;
  const revision = { ...aviso, tipo: 'revision' };
  const datos = [revision, urgente, aviso, { ...aviso, idSucursal: 2 }];
  expect(agruparAvisos(datos, 1).map((g) => g.aviso)).toEqual([urgente, revision]);
  expect(agruparAvisos(datos, null)).toEqual([]);
  expect(agruparAvisos([], 1)).toEqual([]);
});

it('no repite el aviso al cargar, reordenar, retirar ni reconectar', () => {
  const cambio = detectarAltas();
  expect(cambio(['A'])).toBe(false);
  expect(cambio(['A', 'B', 'C'])).toBe(true);
  expect(cambio(['C', 'A', 'B'])).toBe(false);
  expect(cambio(['B'])).toBe(false);
  expect(cambio(null)).toBe(false);
  expect(cambio(['A', 'B'])).toBe(false);
  expect(cambio([])).toBe(false);
  expect(cambio(['A'])).toBe(true);
});
