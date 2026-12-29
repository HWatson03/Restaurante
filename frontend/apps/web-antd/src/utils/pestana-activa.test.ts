/* eslint-disable vue/one-component-per-file -- La prueba monta un formulario dentro de KeepAlive. */
import {
  createApp,
  defineComponent,
  h,
  KeepAlive,
  nextTick,
  ref,
  Teleport,
} from 'vue';

import { expect, it } from 'vitest';

import { usePestanaActiva } from './pestana-activa';

it('oculta el diálogo al cambiar de pestaña y recupera su borrador al volver', async () => {
  const host = document.createElement('div');
  const portal = document.createElement('div');
  document.body.append(host, portal);
  const enFormulario = ref(true);

  const Formulario = defineComponent({
    setup() {
      const activa = usePestanaActiva();
      const borrador = ref('');
      return () =>
        h('div', [
          h(Teleport, { to: portal }, [
            activa.value
              ? h('input', {
                  value: borrador.value,
                  onInput: (evento: Event) => {
                    borrador.value = (evento.target as HTMLInputElement).value;
                  },
                })
              : null,
          ]),
        ]);
    },
  });
  const app = createApp({
    render: () =>
      h(KeepAlive, () =>
        enFormulario.value ? h(Formulario) : h('div', 'Inicio'),
      ),
  });

  try {
    app.mount(host);
    const campo = portal.querySelector('input')!;
    campo.value = 'Borrador sin guardar';
    campo.dispatchEvent(new Event('input'));

    enFormulario.value = false;
    await nextTick();
    expect(host.textContent).toBe('Inicio');
    expect(portal.querySelector('input')).toBeNull();

    enFormulario.value = true;
    await nextTick();
    expect(portal.querySelector('input')?.value).toBe('Borrador sin guardar');
  } finally {
    app.unmount();
    host.remove();
    portal.remove();
  }
});
