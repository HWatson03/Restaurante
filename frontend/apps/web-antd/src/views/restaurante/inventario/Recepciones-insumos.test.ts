import type { Producto, Unidad } from '#/api/restaurante/catalogo';

import { createApp, h, nextTick, ref } from 'vue';

import { afterEach, beforeEach, expect, it, vi } from 'vitest';

import { crearProducto, listarUnidades } from '#/api/restaurante/catalogo';
import { registrarRecepcion } from '#/api/restaurante/recepciones';
import { useSesionStore } from '#/store/sesion';
import { notificarExito } from '#/utils/notificaciones-api';

import Recepciones from './Recepciones.vue';

const { permisos } = vi.hoisted(() => ({ permisos: new Set<string>() }));

vi.mock('#/store/sesion', async () => {
  const { reactive } = await import('vue');
  const sesion = reactive({ idSucursal: 1, tiene: (permiso: string) => permisos.has(permiso) });
  return { useSesionStore: () => sesion };
});

vi.mock('@vben/icons', () => ({ IconifyIcon: { render: () => null } }));
vi.mock('#/utils/notificaciones-api', () => ({ notificarExito: vi.fn() }));
vi.mock('#/api/restaurante/catalogo', () => ({ crearProducto: vi.fn(), listarUnidades: vi.fn() }));
vi.mock('#/api/restaurante/recepciones', () => ({
  listarRecepciones: async () => [],
  opcionesFiltrosRecepciones: async () => ({ articulos: [], observaciones: [], responsables: [] }),
  registrarRecepcion: vi.fn(),
}));

const kilo: Unidad = { activa: true, escala: 6, idSucursal: 1, idUnidadMedida: 1, nombre: 'Kilogramo', simbolo: 'kg', tipo: 'MASA' };
const harina: Producto = {
  activo: true,
  agotado: false,
  archivado: false,
  descripcion: null,
  idCategoriaMenu: null,
  idProducto: 20,
  idSucursal: 1,
  idUnidadBase: 1,
  nombre: 'Harina',
  permiteDevolucion: false,
  permiteReposicion: false,
  tipo: 'INSUMO',
  variantes: [],
};

let limpiar: (() => void) | undefined;

beforeEach(() => {
  vi.resetAllMocks();
  permisos.clear();
  for (const permiso of ['inventario.entradas', 'menu.editar', 'catalogos.consultar']) permisos.add(permiso);
  useSesionStore().idSucursal = 1;
  vi.mocked(listarUnidades).mockResolvedValue([kilo]);
  vi.mocked(crearProducto).mockResolvedValue(harina);
});

afterEach(() => {
  limpiar?.();
  limpiar = undefined;
});

function boton(texto: string, raiz: ParentNode = document) {
  const control = [...raiz.querySelectorAll('button')].find((elemento) => elemento.textContent?.trim() === texto);
  if (!control) throw new Error(`No se encontró «${texto}».`);
  return control;
}

function campo(sufijo: string) {
  const input = document.querySelector<HTMLInputElement>(`input[id$="-${sufijo}"]`);
  if (!input) throw new Error(`No se encontró el campo ${sufijo}.`);
  return input;
}

async function escribir(input: HTMLInputElement, valor: string) {
  input.value = valor;
  input.dispatchEvent(new Event('input', { bubbles: true }));
  await nextTick();
}

async function montar() {
  const articulos = ref<Producto[]>([]);
  const creado = vi.fn((producto: Producto) => articulos.value.push(producto));
  const contenedor = document.createElement('div');
  document.body.append(contenedor);
  const app = createApp(() => h(Recepciones, { activa: true, articulos: articulos.value, onArticuloCreado: creado }));
  limpiar = () => { app.unmount(); contenedor.remove(); };
  app.mount(contenedor);
  await nextTick();
  boton('Recibir insumos').click();
  await vi.waitFor(() => expect(document.querySelector('[role="dialog"]')).not.toBeNull());
  return { articulos, creado };
}

async function abrirAlta(raiz: ParentNode = document) {
  boton('Nuevo insumo', raiz).click();
  await vi.waitFor(() => expect(document.activeElement).toBe(campo('nombre-insumo')));
  await vi.waitFor(() => expect(boton('Guardar insumo').disabled).toBe(false));
}

async function elegirKilo() {
  campo('unidad-insumo').closest('.ant-select')?.querySelector('.ant-select-selector')
    ?.dispatchEvent(new MouseEvent('mousedown', { bubbles: true }));
  const opcion = await vi.waitFor(() => {
    const elemento = document.querySelector<HTMLElement>('.ant-select-item-option[title="Kilogramo (kg)"]');
    if (!elemento) throw new Error('No apareció la unidad kilogramo.');
    return elemento;
  });
  opcion.click();
  await nextTick();
}

function enviarAlta() {
  const formulario = document.querySelector('form[id$="-formulario-insumo"]');
  if (!formulario) throw new Error('No está abierto el formulario del insumo.');
  formulario.dispatchEvent(new Event('submit', { bubbles: true, cancelable: true }));
}

it('crea en la fila elegida sin perder cantidades y bloquea cierres y envíos repetidos', async () => {
  let confirmar: ((producto: Producto) => void) | undefined;
  vi.mocked(crearProducto).mockImplementation(() => new Promise((resolve) => { confirmar = resolve; }));
  const { articulos, creado } = await montar();
  await escribir(campo('total'), '12');
  boton('Agregar otro artículo').click();
  await nextTick();
  const segunda = document.querySelectorAll('section')[1];
  if (!segunda) throw new Error('No apareció el segundo artículo.');
  const totalSegundo = segunda.querySelector<HTMLInputElement>('input[id$="-total"]');
  if (!totalSegundo) throw new Error('Falta el total del segundo artículo.');
  await escribir(totalSegundo, '7');
  await abrirAlta(segunda);
  await escribir(campo('nombre-insumo'), '  Harina  ');
  await elegirKilo();
  enviarAlta();
  enviarAlta();
  await nextTick();
  expect(crearProducto).toHaveBeenCalledOnce();
  expect(crearProducto).toHaveBeenCalledWith({
    idSucursal: 1, idUnidadBase: 1, nombre: 'Harina', permiteDevolucion: false, permiteReposicion: false, tipo: 'INSUMO',
  });
  expect(document.querySelector<HTMLButtonElement>('button[aria-label="Cerrar"]')?.disabled).toBe(true);
  expect(campo('nombre-insumo').disabled).toBe(true);
  confirmar?.(harina);
  await vi.waitFor(() => expect(document.querySelector('form[id$="-formulario-insumo"]')).toBeNull());
  expect(creado).toHaveBeenCalledOnce();
  expect(articulos.value).toEqual([harina]);
  expect([...document.querySelectorAll('section h3')].map((titulo) => titulo.textContent?.trim())).toEqual(['Artículo 1', 'Harina']);
  expect(campo('total').value).toBe('12');
  expect(totalSegundo.value).toBe('7');
  expect(segunda.textContent).toContain('Total recibido (kg)');
  expect(document.activeElement).toBe(segunda.querySelector('input[role="combobox"]'));
  expect(notificarExito).toHaveBeenCalledWith('Insumo creado', expect.any(String));
  expect(registrarRecepcion).not.toHaveBeenCalled();
});

it('valida nombre y unidad antes de crear y conserva el formulario cuando falla la API', async () => {
  await montar();
  await abrirAlta();
  enviarAlta();
  await nextTick();
  expect(campo('nombre-insumo').getAttribute('aria-invalid')).toBe('true');
  expect(document.activeElement).toBe(campo('nombre-insumo'));
  await escribir(campo('nombre-insumo'), 'Harina');
  enviarAlta();
  await nextTick();
  expect(document.activeElement).toBe(campo('unidad-insumo'));
  expect(crearProducto).not.toHaveBeenCalled();
  await elegirKilo();
  vi.mocked(crearProducto).mockRejectedValueOnce(new Error('Nombre duplicado'));
  enviarAlta();
  await vi.waitFor(() => expect(campo('nombre-insumo').disabled).toBe(false));
  expect(campo('nombre-insumo').value).toBe('Harina');
  expect(document.querySelector('form')?.textContent).toContain('Kilogramo (kg)');
  expect(notificarExito).not.toHaveBeenCalled();
  enviarAlta();
  await vi.waitFor(() => expect(crearProducto).toHaveBeenCalledTimes(2));
  await vi.waitFor(() => expect(document.querySelector('section h3')?.textContent).toContain('Harina'));
});

it('vuelve a la recepción al cerrar un alta vacía y confirma el descarte con X y Escape', async () => {
  await montar();
  await escribir(campo('total'), '12');
  await abrirAlta();
  document.querySelector<HTMLButtonElement>('button[aria-label="Cerrar"]')?.click();
  await nextTick();
  expect(document.querySelector('form')).toBeNull();
  expect(campo('total').value).toBe('12');
  await abrirAlta();
  await escribir(campo('nombre-insumo'), 'Harina');
  const escape = new KeyboardEvent('keydown', { bubbles: true, key: 'Escape' });
  Object.defineProperty(escape, 'keyCode', { value: 27 });
  campo('nombre-insumo').dispatchEvent(escape);
  await vi.waitFor(() => expect(document.activeElement).toBe(boton('Seguir editando')));
  boton('Seguir editando').click();
  await nextTick();
  expect(campo('nombre-insumo').value).toBe('Harina');
  document.querySelector<HTMLButtonElement>('button[aria-label="Cerrar"]')?.click();
  await nextTick();
  expect(document.body.textContent).toContain('¿Descartar el nuevo insumo sin guardar?');
  boton('Descartar cambios').click();
  await nextTick();
  expect(document.querySelector('form')).toBeNull();
  expect(campo('total').value).toBe('12');
  expect(crearProducto).not.toHaveBeenCalled();
});

it.each(['menu.editar', 'catalogos.consultar'])('oculta el alta sin el permiso %s', async (permiso) => {
  permisos.delete(permiso);
  await montar();
  expect([...document.querySelectorAll('button')].some((control) => control.textContent?.trim() === 'Nuevo insumo')).toBe(false);
});

it('permite reintentar las unidades sin crear un insumo y excluye las unidades inactivas', async () => {
  await montar();
  vi.mocked(listarUnidades).mockRejectedValueOnce(new Error('Sin conexión'));
  boton('Nuevo insumo').click();
  await vi.waitFor(() => expect(boton('Guardar insumo').disabled).toBe(true));
  await vi.waitFor(() => expect(document.body.textContent).toContain('No se pudieron cargar las unidades de medida.'));
  vi.mocked(listarUnidades).mockResolvedValueOnce([kilo, { ...kilo, activa: false, idUnidadMedida: 2, nombre: 'Unidad antigua' }]);
  boton('Reintentar').click();
  await vi.waitFor(() => expect(boton('Guardar insumo').disabled).toBe(false));
  await elegirKilo();
  expect(document.querySelector('.ant-select-item-option[title="Unidad antigua (kg)"]')).toBeNull();
  expect(crearProducto).not.toHaveBeenCalled();
});

it('descarta una respuesta de creación si se cambia de sucursal aunque se regrese a la inicial', async () => {
  let confirmar: ((producto: Producto) => void) | undefined;
  vi.mocked(crearProducto).mockImplementation(() => new Promise((resolve) => { confirmar = resolve; }));
  const { creado } = await montar();
  await abrirAlta();
  await escribir(campo('nombre-insumo'), 'Harina');
  await elegirKilo();
  enviarAlta();
  await nextTick();
  useSesionStore().idSucursal = 2;
  await nextTick();
  useSesionStore().idSucursal = 1;
  await nextTick();
  confirmar?.(harina);
  await nextTick();
  await nextTick();
  expect(creado).not.toHaveBeenCalled();
  expect(notificarExito).not.toHaveBeenCalled();
});

it('registra la recepción con el insumo creado y la cantidad que ya estaba escrita', async () => {
  vi.mocked(registrarRecepcion).mockResolvedValue({
    cantidadOrigen: null,
    detalles: [],
    fecha: '2026-12-30T15:00:00Z',
    idDetalleOrigen: null,
    idRecepcion: 1,
    recibidoPor: 'encargado',
  });
  await montar();
  await escribir(campo('total'), '12');
  await abrirAlta();
  await escribir(campo('nombre-insumo'), 'Harina');
  await elegirKilo();
  enviarAlta();
  await vi.waitFor(() => expect(document.querySelector('form')).toBeNull());
  boton('Registrar recepción').click();
  await vi.waitFor(() => expect(registrarRecepcion).toHaveBeenCalledWith(1, {
    cantidadOrigen: undefined,
    idDetalleOrigen: undefined,
    lineas: [{ idProducto: 20, motivo: undefined, observada: 0, recibida: 12, tamano: undefined }],
  }, expect.any(String)));
  expect(crearProducto).toHaveBeenCalledOnce();
});
