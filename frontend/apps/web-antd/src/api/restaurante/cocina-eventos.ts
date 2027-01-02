import { useAccessStore } from '@vben/stores';

import { RESTAURANTE_API_URL } from '#/api/request';

export interface EventoSse {
  data: string;
  event: string;
}

/**
 * Parsea bloques SSE completos (separados por línea en blanco) y devuelve
 * el resto incompleto del buffer para concatenarlo con el siguiente fragmento.
 */
export function parsearBloquesSse(buffer: string): {
  eventos: EventoSse[];
  restante: string;
} {
  const normalizado = buffer.replaceAll('\r\n', '\n');
  const partes = normalizado.split('\n\n');
  const restante = partes.pop() ?? '';
  const eventos: EventoSse[] = [];

  for (const bloque of partes) {
    if (!bloque.trim()) continue;
    let event = 'message';
    const datos: string[] = [];
    for (const linea of bloque.split('\n')) {
      if (linea.startsWith(':')) continue;
      if (linea.startsWith('event:')) {
        event = linea.slice(6).trim();
      } else if (linea.startsWith('data:')) {
        datos.push(linea.slice(5).trimStart());
      }
    }
    if (datos.length > 0) {
      eventos.push({ data: datos.join('\n'), event });
    }
  }

  return { eventos, restante };
}

export interface OpcionesSuscripcionCocina {
  alCambiar: (tipo: string) => void;
  alEstado?: (conectado: boolean) => void;
}

/**
 * Abre un stream SSE autenticado con cabecera `Authorization: Bearer` (nunca en URL)
 * para recibir avisos de cambio de cocina de la sucursal activa.
 * Devuelve una función para cerrar la suscripción limpiamente.
 */
export function suscribirEventosCocina(
  idSucursal: number,
  opciones: OpcionesSuscripcionCocina,
): () => void {
  let activo = true;
  let controlador: AbortController | null = null;
  let temporizador: number | undefined;
  let esperaMs = 1500;

  const programarReconexion = () => {
    if (!activo) return;
    opciones.alEstado?.(false);
    temporizador = window.setTimeout(() => {
      temporizador = undefined;
      void conectar();
    }, esperaMs);
    esperaMs = Math.min(esperaMs * 2, 15_000);
  };

  const conectar = async () => {
    if (!activo) return;
    const token = useAccessStore().accessToken;
    if (!token) {
      opciones.alEstado?.(false);
      return;
    }

    controlador = new AbortController();
    try {
      const respuesta = await fetch(
        `${RESTAURANTE_API_URL}/v1/cocina/sucursales/${idSucursal}/eventos`,
        {
          cache: 'no-store',
          headers: {
            Accept: 'text/event-stream',
            Authorization: `Bearer ${token}`,
          },
          method: 'GET',
          signal: controlador.signal,
        },
      );

      if (!activo) return;

      // Ante pérdida de sesión, permiso revocado o sucursal inexistente no se reintenta en bucle.
      if (
        respuesta.status === 401 ||
        respuesta.status === 403 ||
        respuesta.status === 404
      ) {
        opciones.alEstado?.(false);
        return;
      }

      if (!respuesta.ok || !respuesta.body) {
        programarReconexion();
        return;
      }

      esperaMs = 1500;
      opciones.alEstado?.(true);

      const lector = respuesta.body.getReader();
      const decodificador = new TextDecoder();
      let buffer = '';

      while (activo) {
        const { done, value } = await lector.read();
        if (done) break;
        buffer += decodificador.decode(value, { stream: true });
        const { eventos, restante } = parsearBloquesSse(buffer);
        buffer = restante;
        for (const ev of eventos) {
          if (ev.event === 'conectado') {
            opciones.alEstado?.(true);
          } else if (ev.event === 'cocina-actualizada') {
            let tipo = 'cambio';
            try {
              const parsed = JSON.parse(ev.data) as { tipo?: string };
              if (parsed.tipo) tipo = parsed.tipo;
            } catch {
              // Si el payload no es JSON, igualmente se dispara la recarga autorizada.
            }
            opciones.alCambiar(tipo);
          }
        }
      }

      if (activo) {
        programarReconexion();
      }
    } catch {
      if (activo) {
        programarReconexion();
      }
    }
  };

  void conectar();

  return () => {
    activo = false;
    if (temporizador !== undefined) {
      window.clearTimeout(temporizador);
      temporizador = undefined;
    }
    controlador?.abort();
    controlador = null;
    opciones.alEstado?.(false);
  };
}
