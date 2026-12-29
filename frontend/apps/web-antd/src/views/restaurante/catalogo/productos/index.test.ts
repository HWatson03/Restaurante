import { createApp, nextTick } from 'vue';

import { expect, it, vi } from 'vitest';

import * as api from '#/api/restaurante/catalogo';

import Productos from './index.vue';

vi.mock('#/store/sesion', () => ({
  useSesionStore: () => ({
    idSucursal: 1,
    tiene: () => true,
    tieneAlguno: () => true,
  }),
}));

vi.mock('#/api/restaurante/catalogo', () => ({
  crearCategoria: vi.fn(),
  listarCategorias: async () => [],
  listarProductos: async () => ({ contenido: [], totalElementos: 0 }),
  listarUnidades: async () => [],
}));

function boton(texto: string) {
  const elemento = [...document.querySelectorAll('button')].find(
    (item) => item.textContent?.trim() === texto,
  );
  if (!elemento) throw new Error(`No se encontró el botón "${texto}".`);
  return elemento;
}

function ingresar(input: HTMLInputElement | HTMLTextAreaElement, valor: string) {
  input.value = valor;
  input.dispatchEvent(new Event('input', { bubbles: true }));
}

it('crea y selecciona una categoría sin perder el borrador del producto', async () => {
  vi.mocked(api.crearCategoria).mockResolvedValue({
    activa: true,
    descripcion: null,
    idCategoriaMenu: 42,
    idSucursal: 1,
    nombre: 'Bebidas',
  });
  const contenedor = document.createElement('div');
  document.body.append(contenedor);
  const app = createApp(Productos);

  try {
    app.mount(contenedor);
    await nextTick();
    boton('Nuevo producto').click();

    const campos = await vi.waitFor(() => {
      const nombre = document.querySelector<HTMLInputElement>('input[maxlength="160"]');
      const descripcion = document.querySelector<HTMLTextAreaElement>('.ant-modal textarea');
      if (!nombre || !descripcion) throw new Error('El formulario de producto aún no está visible.');
      return { descripcion, nombre };
    });
    ingresar(campos.nombre, 'Jugo');
    ingresar(campos.descripcion, 'Sin azúcar');
    boton('Nueva categoría').click();

    const nombreCategoria = await vi.waitFor(() => {
      const input = document.querySelector<HTMLInputElement>('input[maxlength="100"]');
      if (!input) throw new Error('El diálogo de categoría aún no está visible.');
      return input;
    });
    ingresar(nombreCategoria, 'Bebidas');
    await nextTick();
    boton('Crear categoría').click();

    await vi.waitFor(() => {
      expect(api.crearCategoria).toHaveBeenCalledExactlyOnceWith(1, {
        descripcion: undefined,
        nombre: 'Bebidas',
      });
      const selector = document.getElementById('producto-categoria')?.closest('.ant-select');
      expect(selector?.querySelector('.ant-select-selection-item')?.textContent?.trim()).toBe('Bebidas');
    });
    expect(campos.nombre.value).toBe('Jugo');
    expect(campos.descripcion.value).toBe('Sin azúcar');
  } finally {
    app.unmount();
    contenedor.remove();
  }
});
