import type { App, VNode } from 'vue';

import type { AvisoApi } from '#/utils/notificaciones-api';

import { createApp, nextTick } from 'vue';

import { afterEach, beforeEach, expect, it, vi } from 'vitest';

import { claveAvisoApi, notificarApi } from '#/utils/notificaciones-api';

import NotificacionesApi from './notificaciones-api.vue';

interface Tarjeta {
  class: string;
  key: string;
  message: () => VNode;
  onClose: () => void;
}

const api = vi.hoisted(() => ({ destroy: vi.fn(), open: vi.fn() }));
vi.mock('@vben/icons', () => ({ IconifyIcon: { render: () => null } }));
// Simula solo el contenedor de Ant Design; los eventos y el temporizador son los reales del proveedor.
vi.mock('ant-design-vue', async () => {
  const { defineComponent, h, ref } = await import('vue');
  return {
    Button: defineComponent({
      setup: (_, { slots }) => () => h('button', slots.default?.()),
    }),
    notification: {
      useNotification: () => {
        const tarjetas = ref<Tarjeta[]>([]);
        api.open.mockImplementation((tarjeta: Tarjeta) => {
          const indice = tarjetas.value.findIndex(t => t.key === tarjeta.key);
          if (indice < 0) tarjetas.value.push(tarjeta);
          else tarjetas.value[indice] = tarjeta;
        });
        api.destroy.mockImplementation((clave?: string) => {
          tarjetas.value = clave === undefined ? [] : tarjetas.value.filter(t => t.key !== clave);
        });
        const Contenedor = defineComponent({
          setup: () => () => h('div', tarjetas.value.map(t => h('section', { class: t.class, key: t.key }, [
            t.message(),
            h('button', {
              'aria-label': 'Cerrar notificación',
              onClick: () => { api.destroy(t.key); t.onClose(); },
            }, '×'),
          ]))),
        });
        return [api, Contenedor];
      },
    },
  };
});

let app: App | undefined;
let contenedor: HTMLDivElement;
beforeEach(async () => {
  vi.useFakeTimers({ toFake: ['clearTimeout', 'performance', 'setTimeout'] });
  contenedor = document.createElement('div');
  document.body.append(contenedor);
  app = createApp(NotificacionesApi);
  app.mount(contenedor);
  await nextTick();
});
afterEach(() => {
  app?.unmount();
  app = undefined;
  contenedor.remove();
  vi.clearAllTimers();
  vi.useRealTimers();
  vi.clearAllMocks();
});

async function mostrar(aviso: Partial<AvisoApi> = {}) {
  const datos: AvisoApi = { tipo: 'error', titulo: 'Usuario o contraseña incorrectos', ...aviso };
  notificarApi(datos);
  await nextTick();
  const tarjeta = contenedor.querySelector<HTMLElement>('.notificacion-api');
  if (!tarjeta) throw new Error('No se presentó el aviso.');
  return { clave: claveAvisoApi(datos), tarjeta };
}

it.each(['error', 'success'] as const)('cierra el aviso de %s después de 5 segundos, sin depender de la animación', async (tipo) => {
  const { clave, tarjeta } = await mostrar({ tipo });
  const barra = tarjeta.querySelector('.notificacion-api__progreso');
  expect(barra).not.toBeNull();
  barra?.dispatchEvent(new Event('animationend'));
  await vi.advanceTimersByTimeAsync(4999);
  expect(api.destroy).not.toHaveBeenCalled();
  await vi.advanceTimersByTimeAsync(1);
  expect(api.destroy).toHaveBeenCalledExactlyOnceWith(clave);
});

it('pausa al pasar el cursor por la tarjeta completa y conserva el tiempo restante', async () => {
  const { clave, tarjeta } = await mostrar();
  await vi.advanceTimersByTimeAsync(2000);
  tarjeta.dispatchEvent(new Event('mouseenter'));
  await vi.advanceTimersByTimeAsync(10_000);
  expect(api.destroy).not.toHaveBeenCalled();
  tarjeta.dispatchEvent(new Event('mouseleave'));
  await vi.advanceTimersByTimeAsync(2999);
  expect(api.destroy).not.toHaveBeenCalled();
  await vi.advanceTimersByTimeAsync(1);
  expect(api.destroy).toHaveBeenCalledExactlyOnceWith(clave);
});

it('mantiene la pausa mientras haya foco dentro, incluso después de retirar el cursor', async () => {
  const { clave, tarjeta } = await mostrar();
  await vi.advanceTimersByTimeAsync(1000);
  tarjeta.dispatchEvent(new Event('mouseenter'));
  tarjeta.querySelector<HTMLButtonElement>('.notificacion-api__cerrar')?.focus();
  tarjeta.dispatchEvent(new Event('mouseleave'));
  await vi.advanceTimersByTimeAsync(10_000);
  expect(api.destroy).not.toHaveBeenCalled();
  tarjeta.querySelector<HTMLButtonElement>('[aria-label="Cerrar notificación"]')?.focus();
  await vi.advanceTimersByTimeAsync(10_000);
  expect(api.destroy).not.toHaveBeenCalled();
  const fuera = document.createElement('button');
  contenedor.append(fuera);
  fuera.focus();
  await vi.advanceTimersByTimeAsync(3999);
  expect(api.destroy).not.toHaveBeenCalled();
  await vi.advanceTimersByTimeAsync(1);
  expect(api.destroy).toHaveBeenCalledExactlyOnceWith(clave);
});

it.each([
  { tipo: 'warning' as const },
  { persistente: true, tipo: 'error' as const },
])('conserva el aviso persistente sin barra ni cierre automático: %j', async (aviso) => {
  const { tarjeta } = await mostrar(aviso);
  expect(tarjeta.querySelector('.notificacion-api__progreso')).toBeNull();
  await vi.advanceTimersByTimeAsync(60_000);
  expect(api.destroy).not.toHaveBeenCalled();
});

it('permite presentar una advertencia breve con temporizador', async () => {
  const { clave, tarjeta } = await mostrar({ persistente: false, tipo: 'warning' });
  expect(tarjeta.querySelector('.notificacion-api__progreso')).not.toBeNull();
  await vi.advanceTimersByTimeAsync(5000);
  expect(api.destroy).toHaveBeenCalledExactlyOnceWith(clave);
});

it.each(['.notificacion-api__cerrar', '[aria-label="Cerrar notificación"]'])('cancela el temporizador al cerrar manualmente mediante %s', async (selector) => {
  const { clave, tarjeta } = await mostrar();
  tarjeta.querySelector<HTMLButtonElement>(selector)?.click();
  await vi.advanceTimersByTimeAsync(10_000);
  expect(api.destroy).toHaveBeenCalledExactlyOnceWith(clave);
});

it('reinicia un aviso repetido y descarta los cierres de la versión anterior', async () => {
  const aviso = { clave: 'acceso', tipo: 'error' as const };
  const { clave } = await mostrar(aviso);
  const anterior = api.open.mock.calls[0]![0] as Tarjeta;
  await vi.advanceTimersByTimeAsync(4000);
  await mostrar({ ...aviso, titulo: 'Vuelve a revisar tus datos' });
  anterior.onClose();
  expect(contenedor.querySelectorAll('.notificacion-api')).toHaveLength(1);
  expect(contenedor.textContent).toContain('Vuelve a revisar tus datos');
  await vi.advanceTimersByTimeAsync(4999);
  expect(api.destroy).not.toHaveBeenCalled();
  await vi.advanceTimersByTimeAsync(1);
  expect(api.destroy).toHaveBeenCalledExactlyOnceWith(clave);
});

it('cancela el cierre anterior cuando un aviso se vuelve persistente', async () => {
  const aviso = { clave: 'operacion', tipo: 'error' as const };
  await mostrar(aviso);
  await vi.advanceTimersByTimeAsync(4000);
  const { tarjeta } = await mostrar({ ...aviso, persistente: true });
  expect(tarjeta.querySelector('.notificacion-api__progreso')).toBeNull();
  await vi.advanceTimersByTimeAsync(60_000);
  expect(api.destroy).not.toHaveBeenCalled();
});

it('cancela los temporizadores al desmontar el proveedor', async () => {
  await mostrar();
  app?.unmount();
  app = undefined;
  expect(api.destroy).toHaveBeenCalledExactlyOnceWith();
  await vi.advanceTimersByTimeAsync(10_000);
  expect(api.destroy).toHaveBeenCalledTimes(1);
});
