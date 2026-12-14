/**
 * Reglas de caja que la cajera ve antes de enviar al servidor.
 * El servidor sigue siendo la barrera: estas validaciones solo evitan viajes inútiles
 * y explican el motivo con las cifras a la vista.
 */

import { formatearMonto } from '#/utils/restaurante';

/** Redondea a centavos para evitar errores binarios de punto flotante en comparaciones. */
export function redondear(valor: number) {
  // toPrecision elimina el ruido binario (234.49999999999997 -> 234.5) antes de redondear.
  return Math.round(Number((valor * 100).toPrecision(15))) / 100;
}

/** Diferencia entre lo contado y lo esperado. Positiva = sobra; negativa = falta. */
export function diferenciaCierre(esperado: number, contado: number) {
  return redondear(contado - esperado);
}

export function hayDiferencia(diferencia: number) {
  return Math.abs(diferencia) >= 0.005;
}

/** Devuelve el mensaje de error del cierre, o null si puede enviarse. */
export function validarCierre(entrada: {
  contado: number;
  esperado: number;
  motivo: string;
}): null | string {
  if (!Number.isFinite(entrada.contado) || entrada.contado < 0) {
    return 'Indique el efectivo contado.';
  }
  const diferencia = diferenciaCierre(entrada.esperado, entrada.contado);
  if (hayDiferencia(diferencia) && !entrada.motivo.trim()) {
    const sentido = diferencia > 0 ? 'sobra' : 'falta';
    return `El efectivo contado no coincide: ${sentido} ${formatearMonto(Math.abs(diferencia))}. Indique el motivo.`;
  }
  return null;
}

/** Un retiro no puede superar el efectivo disponible en la caja. */
export function validarRetiro(entrada: {
  disponible: number;
  monto: number;
}): null | string {
  if (!(entrada.monto > 0)) return 'Indique un monto mayor a cero.';
  if (entrada.monto > entrada.disponible + Number.EPSILON) {
    return `El retiro supera el efectivo disponible (${formatearMonto(entrada.disponible)}).`;
  }
  return null;
}

/** Un gasto en efectivo sale de caja; los demás métodos no la afectan. */
export function validarGasto(entrada: {
  disponible: number;
  metodo: string;
  monto: number;
}): null | string {
  if (!(entrada.monto > 0)) return 'Indique un monto mayor a cero.';
  if (entrada.metodo === 'EFECTIVO' && entrada.monto > entrada.disponible + Number.EPSILON) {
    return `El gasto en efectivo supera el efectivo disponible (${formatearMonto(entrada.disponible)}).`;
  }
  return null;
}
