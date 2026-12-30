import { afterEach, expect, it, vi } from 'vitest';

import { claveAvisoApi, notificarApi, notificarExito, registrarNotificacionesApi } from './notificaciones-api';

let desconectar: (() => void) | undefined;
afterEach(() => {
  desconectar?.();
  desconectar = undefined;
});

it('entrega un aviso con título y descripción separados', () => {
  const mostrar = vi.fn();
  desconectar = registrarNotificacionesApi(mostrar);
  const aviso = { mensaje: 'Selecciona un icono válido.', tipo: 'error' as const, titulo: 'Datos no válidos' };
  notificarApi(aviso);
  expect(mostrar).toHaveBeenCalledExactlyOnceWith(aviso);
});

it('conserva y agrupa errores repetidos antes de montar el proveedor', () => {
  const aviso = { mensaje: 'No se pudo confirmar la escritura.', tipo: 'warning' as const, titulo: 'Operación sin confirmar' };
  notificarApi(aviso);
  notificarApi({ ...aviso });
  const mostrar = vi.fn();
  desconectar = registrarNotificacionesApi(mostrar);
  expect(mostrar).toHaveBeenCalledExactlyOnceWith(aviso);
  expect(claveAvisoApi({ ...aviso })).toBe(claveAvisoApi(aviso));
});

it('guarda los nuevos avisos después de desmontar el proveedor', () => {
  const anterior = vi.fn();
  registrarNotificacionesApi(anterior)();
  const aviso = { mensaje: 'No tienes permiso.', tipo: 'error' as const, titulo: 'Sin permiso' };
  notificarApi(aviso);
  expect(anterior).not.toHaveBeenCalled();
  const siguiente = vi.fn();
  desconectar = registrarNotificacionesApi(siguiente);
  expect(siguiente).toHaveBeenCalledExactlyOnceWith(aviso);
});

it('envía las confirmaciones de éxito al mismo proveedor', () => {
  const mostrar = vi.fn();
  desconectar = registrarNotificacionesApi(mostrar);
  notificarExito('Icono actualizado', 'inventario-operacion');
  expect(mostrar).toHaveBeenCalledExactlyOnceWith({
    clave: 'inventario-operacion',
    mensaje: undefined,
    tipo: 'success',
    titulo: 'Icono actualizado',
  });
});

it('agrupa confirmaciones de la misma operación sin mezclar errores', () => {
  const primero = { clave: 'inventario-operacion', tipo: 'success' as const, titulo: 'Entrada registrada' };
  const siguiente = { ...primero, titulo: 'Icono actualizado' };
  expect(claveAvisoApi(primero)).toBe(claveAvisoApi(siguiente));
  expect(claveAvisoApi(primero)).not.toBe(claveAvisoApi({ ...primero, tipo: 'error' }));
});

it('conserva la persistencia de un aviso pendiente de atención al montar el proveedor', () => {
  const aviso = {
    mensaje: 'Consulta el resultado antes de volver a registrar la operación.',
    persistente: true,
    tipo: 'warning' as const,
    titulo: 'Operación sin confirmar',
  };
  notificarApi(aviso);
  const mostrar = vi.fn();
  desconectar = registrarNotificacionesApi(mostrar);
  expect(mostrar).toHaveBeenCalledExactlyOnceWith(aviso);
});
