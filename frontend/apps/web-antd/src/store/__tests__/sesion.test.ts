import { createPinia, setActivePinia } from 'pinia';
import { beforeEach, describe, expect, it } from 'vitest';

import { useSesionStore } from '#/store/sesion';

const identidad = {
  idSucursal: 3,
  idUsuario: 9,
  nombreUsuario: 'cajera',
  permisos: ['ventas.consultar', 'caja.abrir'],
};

describe('useSesionStore', () => {
  beforeEach(() => {
    setActivePinia(createPinia());
    globalThis.localStorage?.clear();
  });

  it('expone permisos y sucursal de la identidad cargada', () => {
    const sesion = useSesionStore();
    sesion.establecer(identidad, false);

    expect(sesion.idSucursal).toBe(3);
    expect(sesion.tiene('ventas.consultar')).toBe(true);
    expect(sesion.tiene('reportes.consultar')).toBe(false);
    expect(sesion.tieneAlguno(['reportes.consultar', 'caja.abrir'])).toBe(true);
  });

  it('no concede permisos sin identidad', () => {
    const sesion = useSesionStore();
    expect(sesion.permisos).toEqual([]);
    expect(sesion.idSucursal).toBeNull();
    expect(sesion.tiene('ventas.consultar')).toBe(false);
  });

  it('recuerda el cambio de contraseña obligatorio entre recargas', () => {
    const sesion = useSesionStore();
    sesion.establecer(identidad, true);
    expect(globalThis.localStorage?.getItem('restaurante.debeCambiarPassword')).toBe('true');

    setActivePinia(createPinia());
    expect(useSesionStore().debeCambiarPassword).toBe(true);

    useSesionStore().marcarPasswordCambiada();
    expect(globalThis.localStorage?.getItem('restaurante.debeCambiarPassword')).toBeNull();
  });
});
