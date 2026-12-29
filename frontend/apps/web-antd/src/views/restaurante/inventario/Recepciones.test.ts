import { createApp } from 'vue';

import { expect, it, vi } from 'vitest';

import Recepciones from './Recepciones.vue';

vi.mock('#/store/sesion', () => ({
  useSesionStore: () => ({ idSucursal: 1, tiene: () => true }),
}));

vi.mock('#/api/restaurante/catalogo', () => ({
  listarUnidades: async () => [{ idUnidadMedida: 1, simbolo: 'ud', tipo: 'UNIDAD' }],
}));

vi.mock('#/api/restaurante/recepciones', () => ({
  listarRecepciones: async () => [{
    cantidadOrigen: null,
    detalles: [{
      apta: 15,
      despiezable: true,
      idDetalle: 1,
      idProducto: 2,
      motivo: 'Llegaron con puro hueso',
      nombreProducto: 'Ala',
      observada: 5,
      recibida: 20,
      tamano: 'Grande',
    }],
    fecha: '2026-01-01T15:00:00Z',
    idDetalleOrigen: null,
    idRecepcion: 1,
    recibidoPor: 'encargado',
  }],
  registrarRecepcion: async () => ({ idRecepcion: 1 }),
}));

function prepararRecepciones() {
  const contenedor = document.createElement('div');
  document.body.append(contenedor);
  const app = createApp(Recepciones, {
    activa: true,
    articulos: [{ activo: true, idProducto: 2, idUnidadBase: 1, nombre: 'Ala', tipo: 'INSUMO' }],
  });
  return { app, contenedor };
}

it('muestra la constancia y abre el despiece sin salir de la recepción', async () => {
  const { app, contenedor } = prepararRecepciones();
  try {
    app.mount(contenedor);
    const expandir = await vi.waitFor(() => {
      const control = contenedor.querySelector<HTMLButtonElement>('.ant-table-row-expand-icon');
      if (!control) throw new Error('No apareció la fila de recepción.');
      return control;
    });
    expandir.click();
    await vi.waitFor(() =>
      expect(contenedor.textContent).toMatch(/20\s+recibidas\s*·\s*15\s+aptas/),
    );
    expect(contenedor.textContent).toContain('5 observadas');
    expect(contenedor.textContent).toContain('Llegaron con puro hueso');
    expect(contenedor.textContent).toContain('encargado');
    expect(contenedor.textContent).toContain('Ala · Grande');
    const despiece = [...contenedor.querySelectorAll('button')].find(
      (boton) => boton.textContent?.trim() === 'Despiezar',
    );
    expect(despiece).toBeDefined();
    despiece?.click();
    await vi.waitFor(() =>
      expect(document.body.textContent).toContain('Cuántas unidades de Ala vas a despiezar'),
    );
    expect(document.body.textContent).toContain('Tamaño (opcional)');
  } finally {
    app.unmount();
    contenedor.remove();
  }
});

function boton(texto: string) {
  const elemento = [...document.querySelectorAll('button')].find(
    (item) => item.textContent?.trim() === texto,
  );
  if (!elemento) throw new Error(`No se encontró el botón «${texto}».`);
  return elemento;
}

function ingresar(input: ParentNode, selector: string, valor: string) {
  const campo = input.querySelector<HTMLInputElement>(selector);
  if (!campo) throw new Error(`No se encontró el campo «${selector}».`);
  campo.value = valor;
  campo.dispatchEvent(new Event('input', { bubbles: true }));
  return campo;
}

it('prioriza el total recibido y muestra las piezas no aptas al solicitarlas', async () => {
  const { app, contenedor } = prepararRecepciones();
  try {
    app.mount(contenedor);
    boton('Recibir insumos').click();
    const modal = await vi.waitFor(() => {
      const dialogo = document.querySelector('[role="dialog"]');
      if (!dialogo) throw new Error('El diálogo de recepción no está abierto.');
      return dialogo;
    });
    expect(modal.textContent).toContain('Total recibido');
    expect(modal.textContent).not.toContain('Tamaño (opcional)');
    expect(modal.querySelector('textarea')).toBeNull();
    expect(modal.querySelector('.ant-alert')).toBeNull();
    expect(modal.textContent).not.toContain('Cancelar');
    const articulo = modal.querySelector('input[role="combobox"]');
    await vi.waitFor(() => expect(document.activeElement).toBe(articulo));

    boton('Registrar recepción').focus();
    boton('Registrar recepción').click();
    await vi.waitFor(() =>
      expect(modal.textContent).toContain('Ingresa una cantidad mayor que cero.'),
    );
    expect(document.activeElement).toBe(articulo);

    const selectorArticulo = modal.querySelector('.ant-select-selector');
    selectorArticulo?.dispatchEvent(new MouseEvent('mousedown', { bubbles: true }));
    const opcionAla = await vi.waitFor(() => {
      const opcion = document.querySelector<HTMLElement>('.ant-select-item-option[title="Ala"]');
      if (!opcion) throw new Error('La opción Ala no está visible.');
      return opcion;
    });
    opcionAla.click();
    await vi.waitFor(() => expect(modal.textContent).toContain('Total recibido (ud)'));
    expect(modal.textContent).toContain('Tamaño (opcional)');

    const reportar = boton('Reportar piezas no aptas');
    expect(reportar.getAttribute('aria-expanded')).toBe('false');
    reportar.click();
    await vi.waitFor(() => expect(modal.querySelector('textarea')).not.toBeNull());
    expect(modal.textContent).toContain('Incluye las no aptas en el total.');
    expect(reportar.getAttribute('aria-expanded')).toBe('true');
    const panelObservacion = document.getElementById(reportar.getAttribute('aria-controls') ?? '');
    expect(panelObservacion?.getAttribute('aria-labelledby')).toBe(reportar.id);
    expect(panelObservacion?.querySelector('textarea')).not.toBeNull();
    ingresar(modal, 'input[id$="-total"]', '20');
    ingresar(modal, 'input[id$="-noAptas"]', '5');
    await vi.waitFor(() => expect(modal.textContent).toMatch(/15 al stock\s*·\s*5 observadas/));
    expect(modal.textContent).not.toContain('Incluye las no aptas en el total.');

    boton('Agregar otro artículo').click();
    await vi.waitFor(() =>
      expect([...modal.querySelectorAll('section h3')].map((h) => h.textContent?.trim()))
        .toEqual(['Ala', 'Artículo 2']),
    );
    expect(document.activeElement).toBe(modal.querySelector('section:nth-of-type(2) input[role="combobox"]'));
    const quitarSegundo = modal.querySelector<HTMLButtonElement>('button[aria-label="Quitar artículo 2"]');
    expect(quitarSegundo).not.toBeNull();
    quitarSegundo?.click();
    await vi.waitFor(() => expect(modal.querySelectorAll('section')).toHaveLength(1));
    expect(modal.querySelector('textarea')).not.toBeNull();

    ingresar(modal, 'textarea', 'Llegaron dañadas');
    boton('Registrar recepción').click();
    const aviso = await vi.waitFor(() => {
      const tarjeta = document.querySelector('.ant-notification-topRight .notificacion-recepcion');
      if (!tarjeta) throw new Error('No apareció la confirmación de recepción.');
      return tarjeta;
    });
    expect(aviso.textContent).toContain('Recepción registrada');
    const progreso = aviso.querySelector('.notificacion-recepcion-progreso');
    expect(progreso).not.toBeNull();
    boton('Cerrar').click();
    await vi.waitFor(() => expect(document.querySelector('.notificacion-recepcion')).toBeNull());
  } finally {
    app.unmount();
    contenedor.remove();
  }
});

it('cierra sin datos y protege el borrador al cerrar con Escape o con la X', async () => {
  const { app, contenedor } = prepararRecepciones();
  try {
    app.mount(contenedor);
    const abrir = boton('Recibir insumos');
    abrir.click();
    const cerrar = () => {
      const control = document.querySelector<HTMLButtonElement>('button[aria-label="Cerrar"]');
      if (!control) throw new Error('El diálogo de recepción no está abierto.');
      return control;
    };
    await vi.waitFor(cerrar);
    cerrar().click();
    await vi.waitFor(() => expect(document.activeElement).toBe(abrir));
    expect(document.body.textContent).not.toContain('Descartar cambios');

    abrir.click();
    await vi.waitFor(() =>
      expect(document.activeElement).toBe(document.querySelector('input[role="combobox"]')),
    );
    const cantidad = ingresar(document, 'input[id$="-total"]', '20');
    cantidad.focus();
    const escape = new KeyboardEvent('keydown', { bubbles: true, key: 'Escape' });
    Object.defineProperty(escape, 'keyCode', { value: 27 });
    cantidad.dispatchEvent(escape);

    await vi.waitFor(() => expect(document.activeElement).toBe(boton('Seguir editando')));
    boton('Seguir editando').click();
    await vi.waitFor(() => expect(document.activeElement).toBe(cantidad));
    expect(cantidad.value).toBe('20');

    cerrar().click();
    await vi.waitFor(() => expect(boton('Descartar cambios')).toBeDefined());
    boton('Descartar cambios').click();
    await vi.waitFor(() => expect(document.activeElement).toBe(abrir));
  } finally {
    app.unmount();
    contenedor.remove();
  }
});
