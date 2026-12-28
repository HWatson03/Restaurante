import type { Componente, Existencia, Pendiente, Pieza, Plantilla } from '#/api/restaurante/cocina';

export function rendimiento(plantilla: Plantilla[], pollos: number): Pieza[] {
  return plantilla.map(p => ({
    cantidad: p.cantidad * pollos, idProducto: p.id_producto, tamano: '',
  }));
}

export function agruparPedidos(filas: Pendiente[]) {
  const grupos = new Map<number, Pendiente[]>();
  for (const fila of filas) {
    const lineas = grupos.get(fila.id_despacho) ?? [];
    lineas.push(fila);
    grupos.set(fila.id_despacho, lineas);
  }
  return Array.from(grupos.values(), lineas => ({
    datos: lineas[0]!, lineas, listo: lineas.every(l => !!l.lista),
  }));
}

export function fichaReserva(lineas: Pendiente[]) {
  const d = lineas[0]!;
  return [
    `RESERVA #${d.id_despacho} · PENDIENTE DE PAGO`,
    d.nombre_referencia || '........................',
    d.para_llevar ? 'PARA LLEVAR' : d.canal,
    ...lineas.map(p => `${p.cantidad} × ${p.nombre} ${p.tamano || '(tamaño pendiente)'}`),
    'Confirmar el precio antes de cobrar.',
  ].join('\n');
}

export function disponibilidad(componentes: Componente[], filas: Existencia[], variante: number) {
  const piezas = componentes.filter(p => p.id_variante_producto === variante);
  if (!piezas.length) return null;
  function capacidad(soloListas: boolean) {
    const grupos = new Set(piezas.map(p => p.id_producto));
    let maximo = Infinity;
    for (const id of grupos) {
      const requisitos = piezas.filter(p => p.id_producto === id);
      const stock = filas.filter(f => !f.revisar && f.id_producto === id && (!soloListas || f.lista));
      const total = stock.reduce((n, f) => n + f.libres, 0);
      const porPlato = requisitos.reduce((n, p) => n + p.cantidad, 0);
      let alto = Math.floor(total / porPlato);
      let bajo = 0;
      const sinClasificar = stock.filter(f => !f.tamano).reduce((n,f) => n + f.libres,0);
      while (bajo < alto) {
        const media = Math.ceil((alto + bajo) / 2);
        const faltan = requisitos.filter(p => p.tamano).reduce((n,p) => {
          const conocidas = stock.filter(f => f.tamano === p.tamano).reduce((a,f) => a + f.libres,0);
          return n + Math.max(0, media * p.cantidad - conocidas);
        },0);
        if (faltan > sinClasificar) alto = media - 1;
        else bajo = media;
      }
      maximo = Math.min(maximo, bajo);
    }
    return maximo;
  }
  const listas = capacidad(true);
  return { espera: capacidad(false) - listas, listas };
}
