import type { EstadoCocina } from '#/api/restaurante/cocina';

import { createApp, nextTick } from 'vue';

import { expect, it, vi } from 'vitest';

import { estadoCocina, registrarCocina } from '#/api/restaurante/cocina';

import CocinaViva from './CocinaViva.vue';
import Ventas from './index.vue';

vi.mock('#/store/sesion', () => ({
  useSesionStore: () => ({ idSucursal: 1, tiene: () => true }),
}));
vi.mock('#/api/restaurante/cocina', () => ({
  estadoCocina: vi.fn(), registrarCocina: vi.fn(),
}));
vi.mock('#/api/restaurante/ventas', () => ({}));
vi.mock('#/api/restaurante/catalogo', () => ({
  listarProductos: async () => ({ contenido: [], pagina: 0, totalPaginas: 1 }),
}));

function datos(): EstadoCocina {
  return {
    articulos:[1], composicion:[], consumos:[], movimientos:[], pendientes:[], plantillas:[],
    existencias:[{
      estimada:null, id_pieza:2,id_producto:1,id_tanda:3,inicio:'2026-01-01T12:00:00Z',
      libres:4,lista:null,nombre:'Ala',reservadas:2,revisar:false,tamano:'',
    }],
  };
}

it('muestra la tanda sin cronómetro y confirma con una sola acción', async () => {
  vi.mocked(registrarCocina).mockResolvedValue({idDespacho:null,idOperacion:1});
  const contenedor = document.createElement('div');
  const app = createApp(CocinaViva,{datos:datos(),insumos:[],productos:[],pendientes:false});
  try {
    app.mount(contenedor);
    await nextTick();
    expect(contenedor.textContent).toContain('Sin tiempo estimado');
    expect(contenedor.textContent).toContain('4 en espera libres');
    const boton = Array.from(contenedor.querySelectorAll('button')).find(b => b.textContent?.includes('Marcar tanda lista'));
    expect(boton).toBeDefined();
    boton?.click();
    expect(registrarCocina).toHaveBeenCalledWith(1,'lista',{idTanda:3},expect.any(String));
  } finally {
    app.unmount();
  }
});

it('integra cocina, pendientes y referencia opcional en la carta', async () => {
  vi.mocked(estadoCocina).mockResolvedValue(datos());
  const contenedor = document.createElement('div');
  const app = createApp(Ventas);
  try {
    app.mount(contenedor);
    await nextTick();
    expect(contenedor.textContent).toContain('Cocina en vivo');
    expect(contenedor.textContent).toContain('Pendientes');
    expect(contenedor.querySelector('input[placeholder*="apellido"]')).not.toBeNull();
  } finally {
    app.unmount();
  }
});
