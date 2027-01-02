import { describe, expect, it } from 'vitest';

import { resolverRutaInicial, RUTA_INICIO } from '#/utils/inicio-perfil';

describe('resolverRutaInicial', () => {
  it('envía a inicio cuando el usuario no tiene permisos en la sucursal', () => {
    expect(resolverRutaInicial([])).toBe(RUTA_INICIO);
  });

  it('envía al cajero a Ventas incluso si consulta cocina y opera caja', () => {
    expect(
      resolverRutaInicial([
        'ventas.consultar',
        'ventas.cobrar',
        'cocina.consultar',
        'cocina.despachar',
        'caja.abrir',
        'caja.cerrar',
        'gastos.registrar',
      ]),
    ).toBe('/ventas');
  });

  it('envía a Ventas cuando solo tiene consulta de ventas', () => {
    expect(resolverRutaInicial(['ventas.consultar'])).toBe('/ventas');
  });

  it('envía al cocinero a Cocina sin exigir ventas.consultar', () => {
    expect(
      resolverRutaInicial([
        'cocina.consultar',
        'cocina.preparar',
        'cocina.despachar',
        'recetas.consultar',
        'menu.consultar',
      ]),
    ).toBe('/cocina');
  });

  it('envía al almacenero a Inventario', () => {
    expect(
      resolverRutaInicial([
        'inventario.consultar',
        'inventario.entradas',
        'inventario.mermas',
        'inventario.ajustes',
        'proveedores.administrar',
      ]),
    ).toBe('/inventario');
  });

  it('envía a gerencia y administración a Inicio', () => {
    expect(
      resolverRutaInicial([
        'ventas.consultar',
        'ventas.cobrar',
        'reportes.consultar',
      ]),
    ).toBe(RUTA_INICIO);
    expect(
      resolverRutaInicial(['inventario.consultar', 'usuarios.consultar']),
    ).toBe(RUTA_INICIO);
    expect(resolverRutaInicial(['roles.administrar'])).toBe(RUTA_INICIO);
  });

  it('envía a Inicio cuando el usuario combina varios puestos operativos', () => {
    expect(
      resolverRutaInicial([
        'ventas.consultar',
        'ventas.cobrar',
        'inventario.consultar',
      ]),
    ).toBe(RUTA_INICIO);
    expect(
      resolverRutaInicial(['cocina.consultar', 'inventario.consultar']),
    ).toBe(RUTA_INICIO);
  });

  it('envía a Inicio si solo tiene permisos auxiliares fuera de puestos operativos', () => {
    expect(resolverRutaInicial(['menu.consultar', 'caja.abrir'])).toBe(
      RUTA_INICIO,
    );
  });
});
