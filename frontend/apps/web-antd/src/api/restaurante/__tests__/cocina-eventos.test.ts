import { describe, expect, it } from 'vitest';

import { parsearBloquesSse } from '#/api/restaurante/cocina-eventos';

describe('parsearBloquesSse', () => {
  it('extrae eventos completos y conserva el fragmento incompleto', () => {
    const entrada =
      'event: conectado\ndata: {"tipo":"conectado"}\n\n' +
      'event: cocina-actualizada\ndata: {"tipo":"tanda"}\n\n' +
      'event: cocina-actualizada\ndata: {"tipo":"parc';

    const { eventos, restante } = parsearBloquesSse(entrada);

    expect(eventos).toEqual([
      { data: '{"tipo":"conectado"}', event: 'conectado' },
      { data: '{"tipo":"tanda"}', event: 'cocina-actualizada' },
    ]);
    expect(restante).toBe('event: cocina-actualizada\ndata: {"tipo":"parc');
  });

  it('soporta saltos CRLF e ignora comentarios keep-alive', () => {
    const entrada =
      ': heartbeat\r\n\r\nevent: cocina-actualizada\r\ndata: {"tipo":"despacho"}\r\n\r\n';
    const { eventos, restante } = parsearBloquesSse(entrada);

    expect(eventos).toEqual([
      { data: '{"tipo":"despacho"}', event: 'cocina-actualizada' },
    ]);
    expect(restante).toBe('');
  });
});
