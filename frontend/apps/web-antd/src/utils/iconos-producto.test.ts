import { describe, expect, it } from 'vitest';

import { filtrarIconosProducto, ICONO_PRODUCTO_PREDETERMINADO, iconoProducto } from './iconos-producto';

describe('icono del producto', () => {
  it.each([undefined, null, '', 'icono:desconocido'])('usa el paquete sin un icono admitido (%s)', (valor) => {
    expect(iconoProducto(valor)).toBe(ICONO_PRODUCTO_PREDETERMINADO);
  });

  it('respeta el icono elegido sin depender del nombre del artículo', () => {
    expect(iconoProducto('mdi:bottle-soda-classic-outline')).toBe('mdi:bottle-soda-classic-outline');
    expect(iconoProducto('lucide:carrot')).toBe('lucide:carrot');
  });

  it('busca sin distinguir mayúsculas ni tildes', () => {
    expect(filtrarIconosProducto('  CAFE  ').map((opcion) => opcion.icono)).toContain('lucide:coffee');
    expect(filtrarIconosProducto('  ÁRROZ  ').map((opcion) => opcion.icono)).toEqual(['mdi:rice']);
  });

  it('encuentra términos relacionados con el nombre visible', () => {
    expect(filtrarIconosProducto('plátano').map((opcion) => opcion.icono)).toEqual(['lucide:banana']);
    expect(filtrarIconosProducto('lavavajillas').map((opcion) => opcion.icono)).toEqual(['lucide:soap-dispenser-droplet']);
  });

  it('combina el grupo con todos los términos de búsqueda', () => {
    expect(filtrarIconosProducto('trucha entero', 'Carnes y pescados').map((opcion) => opcion.icono)).toEqual(['lucide:fish-symbol']);
    expect(filtrarIconosProducto('arroz', 'Bebidas')).toEqual([]);
    expect(filtrarIconosProducto('', 'Limpieza').every((opcion) => opcion.grupo === 'Limpieza')).toBe(true);
  });

  it('no ofrece coincidencias para un término desconocido', () => {
    expect(filtrarIconosProducto('sin-coincidencias-xyz')).toEqual([]);
  });
});
