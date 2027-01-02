import type { Componente, Existencia, Pendiente, Pieza, Plantilla } from '#/api/restaurante/cocina';

export function resumirExistencias(filas: Existencia[]) {
  return filas.reduce((resumen, fila) => {
    resumen.apartadas += fila.reservadas;
    if (fila.revisar) {
      resumen.revisiones += 1;
      resumen.porVerificar += fila.libres + fila.reservadas;
    } else if (fila.lista) {
      resumen.listas += fila.libres;
    } else {
      resumen.preparando += fila.libres;
    }
    return resumen;
  }, { apartadas: 0, listas: 0, porVerificar: 0, preparando: 0, revisiones: 0 });
}

export function agruparExistencias(filas: Existencia[]) {
  const grupos = new Map<string, Existencia[]>();
  for (const fila of filas) {
    const clave = JSON.stringify([fila.id_producto, fila.tamano]);
    const grupo = grupos.get(clave) ?? [];
    grupo.push(fila);
    grupos.set(clave, grupo);
  }
  return Array.from(grupos, ([clave, grupo]) => ({
    clave,
    nombre: grupo[0]!.nombre,
    tamano: grupo[0]!.tamano,
    ...resumirExistencias(grupo),
  })).sort((a, b) => a.nombre.localeCompare(b.nombre, 'es') || a.tamano.localeCompare(b.tamano, 'es'));
}

export function agruparTandas(filas: Existencia[]) {
  const grupos = new Map<number, Existencia[]>();
  for (const fila of filas) {
    const grupo = grupos.get(fila.id_tanda) ?? [];
    grupo.push(fila);
    grupos.set(fila.id_tanda, grupo);
  }
  return Array.from(grupos.values(), grupo => ({
    agotada: grupo.every(fila => !fila.revisar && fila.libres === 0 && fila.reservadas === 0),
    cabecera: grupo[0]!,
    filas: grupo,
    resumen: resumirExistencias(grupo),
  }));
}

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

/**
 * Proyecta las existencias libres de cocina descontando las piezas que ya
 * ocupan las líneas del carrito actual. Prioriza piezas listas y de tamaño
 * exacto antes de consumir sin clasificar o en preparación.
 */
export function existenciasConCarrito(
  componentes: Componente[],
  filas: Existencia[],
  carrito: readonly { cantidad: number; idVariante: number }[],
): Existencia[] {
  if (!carrito.length || !filas.length || !componentes.length) {
    return filas;
  }

  const copia = filas.map((f) => ({ ...f }));

  const consumir = (idProducto: number, tamano: string, cantidad: number) => {
    let restante = cantidad;
    const prioridades: ((f: Existencia) => boolean)[] = tamano
      ? [
          (f) => !f.revisar && f.id_producto === idProducto && f.lista && f.tamano === tamano,
          (f) => !f.revisar && f.id_producto === idProducto && f.lista && !f.tamano,
          (f) => !f.revisar && f.id_producto === idProducto && !f.lista && f.tamano === tamano,
          (f) => !f.revisar && f.id_producto === idProducto && !f.lista && !f.tamano,
        ]
      : [
          (f) => !f.revisar && f.id_producto === idProducto && f.lista,
          (f) => !f.revisar && f.id_producto === idProducto && !f.lista,
        ];

    for (const criterio of prioridades) {
      if (restante <= 0) break;
      for (const fila of copia) {
        if (restante <= 0) break;
        if (!criterio(fila) || fila.libres <= 0) continue;
        const usado = Math.min(fila.libres, restante);
        fila.libres -= usado;
        restante -= usado;
      }
    }
  };

  for (const item of carrito) {
    if (item.cantidad <= 0) continue;
    const piezas = componentes.filter(
      (c) => c.id_variante_producto === item.idVariante,
    );
    for (const pieza of piezas) {
      consumir(pieza.id_producto, pieza.tamano, pieza.cantidad * item.cantidad);
    }
  }

  return copia;
}
