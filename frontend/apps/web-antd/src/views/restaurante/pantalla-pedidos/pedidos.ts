export interface OrdenPublica {
  estado: 'LISTO' | 'PREPARANDO';
  numero: number;
}

export interface PanelRetiro {
  idSucursal: number;
  ordenes: readonly OrdenPublica[];
}

/** El origen debe entregar únicamente las órdenes vigentes de una jornada. */
export function separarOrdenes(panel: null | PanelRetiro, idSucursal: null | number) {
  const preparando: number[] = [];
  const listos: number[] = [];
  if (panel && panel.idSucursal === idSucursal && idSucursal !== null) {
    const estados = new Map<number, OrdenPublica['estado']>();
    for (const { numero, estado } of panel.ordenes) {
      if (!Number.isSafeInteger(numero) || numero < 1) continue;
      if (estado === 'LISTO' || estado === 'PREPARANDO') estados.set(numero, estado);
    }
    for (const [numero, estado] of estados) {
      (estado === 'LISTO' ? listos : preparando).push(numero);
    }
  }
  return { listos, preparando };
}

export function paginar(numeros: readonly number[], turno: number) {
  const capacidad = 6;
  const paginas = Math.max(1, Math.ceil(numeros.length / capacidad));
  const indice = turno % paginas;
  const inicio = indice * capacidad;
  return { pagina: indice + 1, paginas, visibles: numeros.slice(inicio, inicio + capacidad) };
}
