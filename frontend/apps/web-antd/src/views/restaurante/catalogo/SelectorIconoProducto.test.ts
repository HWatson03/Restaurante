import { createApp, h, nextTick, ref } from 'vue';

import { expect, it, vi } from 'vitest';

import SelectorIconoProducto from './SelectorIconoProducto.vue';

vi.mock('@vben/icons', () => ({ IconifyIcon: { render: () => null } }));

it('permite elegir un icono y regresar al predeterminado', async () => {
  const seleccion = ref<null | string>(null);
  const contenedor = document.createElement('div');
  const app = createApp(() => h(SelectorIconoProducto, {
    modelValue: seleccion.value,
    'onUpdate:modelValue': (valor: null | string) => { seleccion.value = valor; },
  }));
  try {
    app.mount(contenedor);
    const botones = [...contenedor.querySelectorAll('button')];
    const botella = botones.find((boton) => boton.textContent?.trim() === 'Botella');
    const predeterminado = botones.find((boton) => boton.textContent?.trim() === 'Predeterminado');
    expect(predeterminado?.getAttribute('aria-pressed')).toBe('true');

    botella?.click();
    await nextTick();
    expect(seleccion.value).toBe('mdi:bottle-soda-classic-outline');
    expect(botella?.getAttribute('aria-pressed')).toBe('true');

    predeterminado?.click();
    await nextTick();
    expect(seleccion.value).toBeNull();
    expect(predeterminado?.getAttribute('aria-pressed')).toBe('true');
  } finally {
    app.unmount();
  }
});

it('bloquea el grupo de opciones durante el guardado', () => {
  const contenedor = document.createElement('div');
  const app = createApp(() => h(SelectorIconoProducto, { disabled: true, modelValue: null }));
  try {
    app.mount(contenedor);
    expect(contenedor.querySelector('fieldset')?.disabled).toBe(true);
  } finally {
    app.unmount();
  }
});

it('filtra al escribir sin perder la selección y permite limpiar una búsqueda vacía de resultados', async () => {
  const seleccion = ref<null | string>('mdi:bottle-soda-classic-outline');
  const contenedor = document.createElement('div');
  const app = createApp(() => h(SelectorIconoProducto, {
    modelValue: seleccion.value,
    'onUpdate:modelValue': (valor: null | string) => { seleccion.value = valor; },
  }));
  try {
    app.mount(contenedor);
    const buscar = contenedor.querySelector<HTMLInputElement>('input[aria-label="Buscar icono"]');
    if (!buscar) throw new Error('Falta el buscador de iconos.');
    buscar.value = 'ÁRROZ';
    buscar.dispatchEvent(new Event('input', { bubbles: true }));
    await nextTick();

    const opciones = contenedor.querySelector('[aria-label="Opciones de iconos"]');
    expect(opciones?.textContent).toContain('Arroz');
    expect(opciones?.textContent).not.toContain('Botella');
    expect(contenedor.textContent).toContain('Seleccionado: Botella');
    expect(seleccion.value).toBe('mdi:bottle-soda-classic-outline');

    buscar.value = 'sin-coincidencias-xyz';
    buscar.dispatchEvent(new Event('input', { bubbles: true }));
    await nextTick();
    expect(contenedor.textContent).toContain('No hay iconos que coincidan');
    const limpiar = [...contenedor.querySelectorAll('button')].find((boton) => boton.textContent?.trim() === 'Limpiar filtros');
    limpiar?.click();
    await nextTick();

    expect(buscar.value).toBe('');
    expect(contenedor.querySelector('[aria-label="Opciones de iconos"]')?.textContent).toContain('Botella');
    expect(seleccion.value).toBe('mdi:bottle-soda-classic-outline');
  } finally {
    app.unmount();
  }
});
