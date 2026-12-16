import dayjs from 'dayjs';

export type EstadoFechaTexto = 'incompleto' | 'invalido' | 'vacio' | 'valido';

export interface ResultadoFechaTexto {
  /** Fecha en YYYY-MM-DD si estado es 'valido'; '' en los demás casos. */
  iso: string;
  estado: EstadoFechaTexto;
}

/**
 * Deja solo dígitos (máximo 8) y agrega las barras DD/MM/YYYY mientras se escribe.
 */
export function formatearEntradaFecha(texto: string): string {
  const digitos = texto.replace(/\D/g, '').slice(0, 8);
  if (digitos.length <= 2) {
    return digitos;
  }
  if (digitos.length <= 4) {
    return `${digitos.slice(0, 2)}/${digitos.slice(2)}`;
  }
  return `${digitos.slice(0, 2)}/${digitos.slice(2, 4)}/${digitos.slice(4)}`;
}

/**
 * Valida una fecha escrita a mano en DD/MM/YYYY.
 * - 'vacio': sin dígitos (el campo es opcional).
 * - 'incompleto': menos de 8 dígitos, todavía sin error de día o mes.
 * - 'invalido': día o mes imposibles, fecha inexistente o fuera del rango.
 * - 'valido': fecha existente dentro de [minima, maxima], con iso YYYY-MM-DD.
 */
export function validarFechaTexto(
  texto: string,
  minima: dayjs.Dayjs,
  maxima: dayjs.Dayjs,
): ResultadoFechaTexto {
  const digitos = texto.replace(/\D/g, '');
  const invalido: ResultadoFechaTexto = { estado: 'invalido', iso: '' };

  if (digitos.length === 0) {
    return { estado: 'vacio', iso: '' };
  }
  if (digitos.length >= 2 && (Number(digitos.slice(0, 2)) < 1 || Number(digitos.slice(0, 2)) > 31)) {
    return invalido;
  }
  if (digitos.length >= 4 && (Number(digitos.slice(2, 4)) < 1 || Number(digitos.slice(2, 4)) > 12)) {
    return invalido;
  }
  if (digitos.length < 8) {
    return { estado: 'incompleto', iso: '' };
  }

  const dia = Number(digitos.slice(0, 2));
  const mes = Number(digitos.slice(2, 4));
  const anio = Number(digitos.slice(4, 8));
  const fecha = new Date(anio, mes - 1, dia);
  if (
    fecha.getFullYear() !== anio ||
    fecha.getMonth() !== mes - 1 ||
    fecha.getDate() !== dia
  ) {
    return invalido;
  }

  const valor = dayjs(fecha);
  if (valor.isBefore(minima, 'day') || valor.isAfter(maxima, 'day')) {
    return invalido;
  }
  return { estado: 'valido', iso: valor.format('YYYY-MM-DD') };
}
