import { describe, expect, it } from 'vitest';

import {
  apellidosSonValidos,
  ciEsValido,
  correoEsValido,
  fechaNacimientoEsValida,
  nombresSonValidos,
  telefonoEsValido,
} from './persona-validacion';

describe('validación de datos de persona', () => {
  it('acepta correo opcional solo si termina en @gmail.com', () => {
    expect(correoEsValido('')).toBe(true);
    expect(correoEsValido('  persona@gmail.com  ')).toBe(true);
    expect(correoEsValido(' persona@GMAIL.com ')).toBe(true);
    expect(correoEsValido('persona@outlook.com')).toBe(false);
  });

  it('exige al menos un apellido', () => {
    expect(apellidosSonValidos('  ', '')).toBe(false);
    expect(apellidosSonValidos('', 'Lopez')).toBe(true);
  });

  it('acepta CI con grupos de dígitos separados por guiones', () => {
    expect(ciEsValido('123-45-6')).toBe(true);
    expect(ciEsValido('12A')).toBe(false);
    expect(ciEsValido('-123')).toBe(false);
    expect(ciEsValido('1'.repeat(31))).toBe(false);
  });

  it('acepta nombres con acentos y normaliza espacios repetidos', () => {
    expect(nombresSonValidos('  María   José  ')).toBe(true);
    expect(nombresSonValidos('María-José')).toBe(false);
  });

  it('acepta teléfono opcional con entre 8 y 40 dígitos', () => {
    expect(telefonoEsValido('')).toBe(true);
    expect(telefonoEsValido('1234567')).toBe(false);
    expect(telefonoEsValido('12345678')).toBe(true);
  });

  it('rechaza fechas futuras o anteriores al límite de 90 años', () => {
    const hoy = new Date();
    const fechaIso = (fecha: Date) =>
      `${fecha.getFullYear()}-${String(fecha.getMonth() + 1).padStart(2, '0')}-${String(fecha.getDate()).padStart(2, '0')}`;
    const manana = new Date(hoy.getFullYear(), hoy.getMonth(), hoy.getDate() + 1);
    const anterior = new Date(hoy.getFullYear() - 90, hoy.getMonth(), hoy.getDate() - 1);
    const limite = new Date(hoy.getFullYear() - 90, hoy.getMonth(), hoy.getDate());

    expect(fechaNacimientoEsValida(fechaIso(manana))).toBe(false);
    expect(fechaNacimientoEsValida(fechaIso(anterior))).toBe(false);
    expect(fechaNacimientoEsValida(fechaIso(limite))).toBe(true);
    expect(fechaNacimientoEsValida('')).toBe(true);
  });
});
