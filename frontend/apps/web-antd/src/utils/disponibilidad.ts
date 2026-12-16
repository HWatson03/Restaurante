/**
 * Estado de disponibilidad del servidor. Lo alimenta el cliente HTTP cuando una
 * petición no llega al backend (sin respuesta, o un proxy responde 502/503/504),
 * y lo consume el aviso global, que queda visible hasta que el servidor responde.
 */
import { reactive } from 'vue';

export const MENSAJE_NO_DISPONIBLE =
  'En estos momentos el sistema no está disponible. Vuelva a intentar en unos minutos.';

export const MENSAJE_ESCRITURA_NO_CONFIRMADA =
  'No se pudo confirmar la operación porque el sistema no está disponible. Vuelva a intentar en unos minutos; si la operación ya aparece registrada, no la repita.';

const ESTADOS_DE_CAIDA = [502, 503, 504];

/** Verdadero si el fallo indica que el servidor no atendió, no un error de la operación. */
export function esCaidaDelServidor(error: any): boolean {
  if (!error) return false;
  // Una petición cancelada por la propia aplicación no es una caída.
  if (error.code === 'ERR_CANCELED' || error.name === 'CanceledError') return false;
  if (!error.response) return true;
  return ESTADOS_DE_CAIDA.includes(error.response.status);
}

export const estadoServicio = reactive({
  caido: false,
  desde: null as null | number,
  intentosFallidos: 0,
});

/** Marca el servidor como no disponible. Es idempotente: varias peticiones fallidas cuentan una caída. */
export function marcarCaido() {
  if (!estadoServicio.caido) {
    estadoServicio.caido = true;
    estadoServicio.desde = Date.now();
  }
  estadoServicio.intentosFallidos += 1;
}

export function marcarOperativo() {
  estadoServicio.caido = false;
  estadoServicio.desde = null;
  estadoServicio.intentosFallidos = 0;
}

/** Espera antes del siguiente intento de verificación: crece con los fallos, con tope de 30 s. */
export function esperaEntreVerificaciones(intentosFallidos: number) {
  return Math.min(30_000, 3_000 + intentosFallidos * 3_000);
}
