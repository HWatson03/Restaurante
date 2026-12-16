/**
 * Reglas de recetas que la cocina o el administrador ven antes de guardar.
 * Espejo de `RecetaService.crearVersion`: el servidor sigue siendo la barrera.
 */

export interface LineaReceta {
  cantidad: number | undefined;
  idProductoInsumo: number | undefined;
}

/** Cuenta decimales de un número tal como lo escribió el usuario. */
export function decimalesDe(valor: number) {
  const texto = String(valor);
  if (texto.includes('e-')) {
    // Notación científica: 1e-7 tiene 7 decimales.
    const [base, exp] = texto.split('e-');
    const decimalesBase = (base!.split('.')[1] ?? '').length;
    return decimalesBase + Number(exp);
  }
  return texto.split('.')[1]?.length ?? 0;
}

/** Devuelve el primer error de la receta, o null si puede guardarse. */
export function validarComponentes(lineas: LineaReceta[]): null | string {
  if (lineas.length === 0) return 'La receta necesita al menos un insumo.';
  if (lineas.length > 100) return 'La receta admite como máximo 100 insumos.';
  const vistos = new Set<number>();
  for (const [indice, linea] of lineas.entries()) {
    const fila = indice + 1;
    if (linea.idProductoInsumo === undefined) {
      return `Fila ${fila}: seleccione el insumo.`;
    }
    if (linea.cantidad === undefined || !Number.isFinite(linea.cantidad)) {
      return `Fila ${fila}: indique la cantidad.`;
    }
    if (linea.cantidad <= 0) {
      return `Fila ${fila}: la cantidad debe ser mayor a cero.`;
    }
    if (decimalesDe(linea.cantidad) > 6) {
      return `Fila ${fila}: la cantidad admite hasta 6 decimales.`;
    }
    if (vistos.has(linea.idProductoInsumo)) {
      return `Fila ${fila}: el insumo está repetido; sume sus cantidades en una sola fila.`;
    }
    vistos.add(linea.idProductoInsumo);
  }
  return null;
}
