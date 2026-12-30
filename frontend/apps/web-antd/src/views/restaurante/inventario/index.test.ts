import { createApp } from 'vue';

import { expect, it, vi } from 'vitest';

import * as inv from '#/api/restaurante/inventario';

import Inventario from './index.vue';

vi.mock('#/store/sesion', () => ({
  useSesionStore: () => ({ idSucursal: 1, tiene: () => true }),
}));

vi.mock('./Recepciones.vue', () => ({ default: { render: () => null } }));

vi.mock('#/api/restaurante/catalogo', () => ({
  listarUnidades: async () => [{ idUnidadMedida: 1, escala: 0, simbolo: 'ud' }],
  listarProductos: async () => ({
    contenido: [
      { idProducto: 2, idUnidadBase: 1, nombre: 'Agua', tipo: 'PRODUCTO' },
      { idProducto: 3, idUnidadBase: 1, nombre: 'Jugo', tipo: 'PRODUCTO' },
    ],
    pagina: 0,
    totalPaginas: 1,
    ultima: true,
  }),
}));

vi.mock('#/api/restaurante/inventario', () => ({
  confirmarConteo: vi.fn(),
  contarArticulo: vi.fn(),
  iniciarConteo: vi.fn(),
  listarAlertas: async () => [],
}));

function boton(texto: string) {
  const control = [...document.querySelectorAll('button')].find(
    (elemento) => elemento.textContent?.trim() === texto,
  );
  if (!control) throw new Error(`No se encontró «${texto}».`);
  return control;
}

function escribir(campo: HTMLInputElement, valor: string) {
  campo.value = valor;
  campo.dispatchEvent(new Event('input', { bubbles: true }));
}

function input(id: string) {
  const campo = document.getElementById(id);
  if (!(campo instanceof HTMLInputElement))
    throw new TypeError(`Falta el campo ${id}.`);
  return campo;
}

it('muestra una cantidad por artículo y confirma solo las cantidades introducidas', async () => {
  const abierto: inv.Conteo = {
    detalles: [2, 3].map((idProducto) => ({
      cantidadContada: null,
      cantidadSistema: 10,
      diferencia: null,
      idProducto,
    })),
    estado: 'ABIERTO',
    fechaCierre: null,
    fechaInicio: '2026-01-01T00:00:00Z',
    idConteoInventario: 7,
    motivo: 'Cierre',
  };
  let guardado = abierto;
  vi.mocked(inv.iniciarConteo).mockResolvedValue(abierto);
  vi.mocked(inv.contarArticulo).mockImplementation(
    async (_sucursal, _conteo, producto, cantidad) => {
      guardado = {
        ...guardado,
        detalles: guardado.detalles.map((fila) =>
          fila.idProducto === producto
            ? { ...fila, cantidadContada: cantidad }
            : fila,
        ),
      };
      return guardado;
    },
  );
  vi.mocked(inv.confirmarConteo).mockResolvedValue({
    ...abierto,
    estado: 'CONFIRMADO',
  });

  const contenedor = document.createElement('div');
  document.body.append(contenedor);
  const app = createApp(Inventario);
  try {
    app.mount(contenedor);
    const tab = [...contenedor.querySelectorAll('label')].find(
      (label) => label.textContent?.trim() === 'Conteo físico',
    );
    expect(tab).toBeDefined();
    tab?.querySelector('input')?.click();
    const selector = await vi.waitFor(() => {
      const articulos = [...contenedor.querySelectorAll('label')].find(
        (label) => label.textContent?.trim().startsWith('Artículos a contar'),
      );
      const control = articulos?.querySelector('.ant-select-selector');
      if (!control) throw new Error('Falta el selector de artículos a contar.');
      return control;
    });
    async function seleccionarArticulos() {
      if (
        selector.querySelector('input')?.getAttribute('aria-expanded') !==
        'true'
      ) {
        selector.dispatchEvent(new MouseEvent('mousedown', { bubbles: true }));
      }
      for (const nombre of ['Agua', 'Jugo']) {
        const opcion = await vi.waitFor(() => {
          const control = document.querySelector<HTMLElement>(
            `.ant-select-item-option[title="${nombre}"]`,
          );
          if (!control) throw new Error(`Falta la opción ${nombre}.`);
          return control;
        });
        opcion.click();
      }
    }
    await seleccionarArticulos();
    await vi.waitFor(() =>
      expect(input('cantidad-conteo-3').disabled).toBe(true),
    );
    const motivo = [...contenedor.querySelectorAll('label')]
      .find((label) => label.textContent?.trim() === 'Motivo')
      ?.querySelector('input');
    if (!motivo) throw new Error('Falta el motivo del conteo.');
    escribir(motivo, 'Borrador');
    await vi.waitFor(() =>
      expect(boton('Iniciar conteo').disabled).toBe(false),
    );
    boton('Limpiar formulario').click();
    await vi.waitFor(() => expect(motivo.value).toBe(''));
    expect(contenedor.querySelector('#cantidad-conteo-3')).toBeNull();
    expect(inv.iniciarConteo).not.toHaveBeenCalled();

    await seleccionarArticulos();
    escribir(motivo, 'Cierre');
    await vi.waitFor(() =>
      expect(boton('Iniciar conteo').disabled).toBe(false),
    );
    boton('Iniciar conteo').click();

    await vi.waitFor(() =>
      expect(input('cantidad-conteo-2').disabled).toBe(false),
    );
    expect(boton('Cancelar conteo').closest('.ant-card-head')).not.toBeNull();
    expect(input('cantidad-conteo-2').value).toBe('');
    expect(input('cantidad-conteo-3').value).toBe('');
    expect(boton('Confirmar conteo').disabled).toBe(true);
    escribir(input('cantidad-conteo-2'), '0');
    escribir(input('cantidad-conteo-3'), '4');
    await vi.waitFor(() =>
      expect(boton('Confirmar conteo').disabled).toBe(false),
    );
    boton('Confirmar conteo').click();

    await vi.waitFor(() =>
      expect(inv.confirmarConteo).toHaveBeenCalledExactlyOnceWith(1, 7),
    );
    expect(inv.contarArticulo).toHaveBeenNthCalledWith(1, 1, 7, 2, 0);
    expect(inv.contarArticulo).toHaveBeenNthCalledWith(2, 1, 7, 3, 4);
  } finally {
    app.unmount();
    contenedor.remove();
  }
});

