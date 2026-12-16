import dayjs from 'dayjs';
import { describe, expect, it } from 'vitest';

import { formatearEntradaFecha, validarFechaTexto } from './fecha-texto';

const minima = dayjs('1936-12-14');
const maxima = dayjs('2026-12-14');

describe('formatearEntradaFecha', () => {
  it('agrega las barras al escribir solo dígitos', () => {
    expect(formatearEntradaFecha('0')).toBe('0');
    expect(formatearEntradaFecha('03')).toBe('03');
    expect(formatearEntradaFecha('030')).toBe('03/0');
    expect(formatearEntradaFecha('0304')).toBe('03/04');
    expect(formatearEntradaFecha('03042')).toBe('03/04/2');
    expect(formatearEntradaFecha('03042004')).toBe('03/04/2004');
  });

  it('ignora letras y separadores escritos a mano', () => {
    expect(formatearEntradaFecha('03/04/2004')).toBe('03/04/2004');
    expect(formatearEntradaFecha('0a3b0c4')).toBe('03/04');
  });

  it('no admite más de 8 dígitos', () => {
    expect(formatearEntradaFecha('030420041')).toBe('03/04/2004');
  });
});

describe('validarFechaTexto', () => {
  it('campo vacío es válido y sin fecha', () => {
    expect(validarFechaTexto('', minima, maxima)).toEqual({ estado: 'vacio', iso: '' });
  });

  it('fecha correcta devuelve YYYY-MM-DD', () => {
    expect(validarFechaTexto('03/04/2004', minima, maxima)).toEqual({
      estado: 'valido',
      iso: '2004-04-03',
    });
  });

  it('mes 0 o mes mayor a 12 es inválido en cuanto se completa la parte', () => {
    expect(validarFechaTexto('03/0', minima, maxima).estado).toBe('incompleto');
    expect(validarFechaTexto('03/00', minima, maxima).estado).toBe('invalido');
    expect(validarFechaTexto('03/00/2004', minima, maxima).estado).toBe('invalido');
    expect(validarFechaTexto('03/13/2004', minima, maxima).estado).toBe('invalido');
  });

  it('día 0 o mayor a 31 es inválido', () => {
    expect(validarFechaTexto('00/04/2004', minima, maxima).estado).toBe('invalido');
    expect(validarFechaTexto('32/04/2004', minima, maxima).estado).toBe('invalido');
  });

  it('fechas inexistentes son inválidas', () => {
    expect(validarFechaTexto('31/02/2000', minima, maxima).estado).toBe('invalido');
    expect(validarFechaTexto('29/02/2001', minima, maxima).estado).toBe('invalido');
    expect(validarFechaTexto('29/02/2000', minima, maxima).estado).toBe('valido');
  });

  it('fecha futura es inválida', () => {
    expect(validarFechaTexto('15/12/2026', minima, maxima).estado).toBe('invalido');
    expect(validarFechaTexto('14/12/2026', minima, maxima).estado).toBe('valido');
  });

  it('más de 90 años de antigüedad es inválido; exactamente 90 años es válido', () => {
    expect(validarFechaTexto('13/12/1936', minima, maxima).estado).toBe('invalido');
    expect(validarFechaTexto('14/12/1936', minima, maxima).estado).toBe('valido');
  });

  it('fecha incompleta no es válida todavía', () => {
    expect(validarFechaTexto('03/04/200', minima, maxima)).toEqual({
      estado: 'incompleto',
      iso: '',
    });
  });
});
