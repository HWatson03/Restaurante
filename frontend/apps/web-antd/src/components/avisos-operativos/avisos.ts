export type Prioridad = 'alta' | 'media' | 'normal';

export interface AvisoOperativo {
  accion?: string;
  detalle: string;
  idSucursal: number;
  objeto: string;
  prioridad: Prioridad;
  tipo: string;
  titulo: string;
  version: number;
}

const orden = { alta: 0, media: 1, normal: 2 };

export function agruparAvisos(avisos: readonly AvisoOperativo[], sucursal: null | number) {
  const grupos = new Map<string, AvisoOperativo>();
  for (const aviso of avisos) {
    if (sucursal === null || aviso.idSucursal !== sucursal) continue;
    const clave = JSON.stringify([sucursal, aviso.tipo, aviso.objeto]);
    const anterior = grupos.get(clave);
    if (!anterior || aviso.version > anterior.version) grupos.set(clave, aviso);
  }
  return [...grupos].map(([clave, aviso]) => ({ aviso, clave }))
    .sort((a, b) => orden[a.aviso.prioridad] - orden[b.aviso.prioridad]);
}
