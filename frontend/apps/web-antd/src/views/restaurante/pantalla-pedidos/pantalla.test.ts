import type { PanelRetiro } from './pedidos';

import { createApp, defineComponent, h, nextTick, ref } from 'vue';

import { expect, it, vi } from 'vitest';

import PantallaPedidos from './index.vue';

vi.mock('@vben/icons', () => ({ IconifyIcon: { render: () => null } }));

it('retira las órdenes al cambiar la sucursal, perder conexión o entregar', async () => {
  const panel = ref<PanelRetiro>({
    idSucursal: 1,
    ordenes: [{ estado: 'LISTO', numero: 45 }],
  });
  const sucursal = ref(1);
  const conectado = ref(true);
  const host = document.createElement('div');
  const app = createApp(defineComponent({
    setup: () => () => h(PantallaPedidos, {
      estado: conectado.value ? 'conectado' : 'desconectado',
      idSucursal: sucursal.value,
      panel: panel.value,
      sucursal: 'Sucursal de prueba',
    }),
  }));
  app.mount(host);
  try {
    expect(host.textContent).toContain('#45');
    sucursal.value = 2;
    await nextTick();
    expect(host.textContent).not.toContain('#45');
    sucursal.value = 1;
    conectado.value = false;
    await nextTick();
    expect(host.textContent).toContain('Sin conexión');
    expect(host.textContent).not.toContain('#45');
    conectado.value = true;
    panel.value = { idSucursal: 1, ordenes: [] };
    await nextTick();
    expect(host.textContent).toContain('Sin pedidos');
    expect(host.textContent).not.toContain('#45');
  } finally {
    app.unmount();
  }
});
