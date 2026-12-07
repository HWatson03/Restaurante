/** Utilidades de presentación compartidas por las pantallas de Restaurante. */

/** Montos en bolivianos, con dos decimales. `null` se muestra como guion. */
export function formatearMonto(valor: null | number | string | undefined) {
  if (valor === null || valor === undefined || valor === '') return '—';
  const numero = Number(valor);
  if (Number.isNaN(numero)) return '—';
  return `Bs ${numero.toLocaleString('es-BO', {
    maximumFractionDigits: 2,
    minimumFractionDigits: 2,
  })}`;
}

/** Cantidades de inventario: hasta 6 decimales, sin ceros sobrantes. */
export function formatearCantidad(valor: null | number | string | undefined) {
  if (valor === null || valor === undefined || valor === '') return '—';
  const numero = Number(valor);
  if (Number.isNaN(numero)) return '—';
  return numero.toLocaleString('es-BO', { maximumFractionDigits: 6 });
}

/** Fecha y hora local de un `Instant` (ISO) o de un `LocalDateTime`. */
export function formatearFechaHora(valor: null | string | undefined) {
  if (!valor) return '—';
  const fecha = new Date(valor);
  if (Number.isNaN(fecha.getTime())) return valor;
  return fecha.toLocaleString('es-BO', {
    day: '2-digit',
    hour: '2-digit',
    minute: '2-digit',
    month: '2-digit',
    year: 'numeric',
  });
}

/** Fecha `yyyy-MM-dd` de hoy en la zona local (para filtros por defecto). */
export function hoyISO() {
  const ahora = new Date();
  const mes = String(ahora.getMonth() + 1).padStart(2, '0');
  const dia = String(ahora.getDate()).padStart(2, '0');
  return `${ahora.getFullYear()}-${mes}-${dia}`;
}

/** Descarga un `Blob` como archivo en el navegador. */
export function descargarBlob(blob: Blob, nombre: string) {
  const url = URL.createObjectURL(blob);
  const enlace = document.createElement('a');
  enlace.href = url;
  enlace.download = nombre;
  document.body.append(enlace);
  enlace.click();
  enlace.remove();
  URL.revokeObjectURL(url);
}

/** Etiquetas en español de los estados que devuelve el backend. */
export const ETIQUETA_ESTADO: Record<string, string> = {
  ABIERTA: 'Abierta',
  ABIERTO: 'Abierto',
  ANULADO: 'Anulado',
  CANCELADO: 'Cancelado',
  CERRADA: 'Cerrada',
  CERRADO: 'Cerrado',
  CONFIRMADO: 'Confirmado',
  COBRADO: 'Cobrado',
  ORDENADO: 'Ordenado',
  PENDIENTE: 'Pendiente',
  REGISTRADO: 'Registrado',
  REVERTIDO: 'Revertido',
};

export function etiquetaEstado(estado: null | string | undefined) {
  if (!estado) return '—';
  return ETIQUETA_ESTADO[estado] ?? estado;
}

/**
 * Ejecuta una operación contra el backend y devuelve `undefined` si falla.
 * El interceptor de `request.ts` ya muestra el motivo, así que aquí solo se
 * evita la promesa rechazada en manejadores de eventos y `onMounted`.
 */
export async function intentar<T>(
  operacion: () => Promise<T>,
): Promise<T | undefined> {
  try {
    return await operacion();
  } catch {
    return undefined;
  }
}

/**
 * Como `intentar`, pero para operaciones sin cuerpo de respuesta (204):
 * devuelve `true` si se completaron y `false` si fallaron.
 */
export async function ejecutar(
  operacion: () => Promise<unknown>,
): Promise<boolean> {
  try {
    await operacion();
    return true;
  } catch {
    return false;
  }
}

/**
 * Devuelve el valor o lanza un error si falta. Sustituye a `!` en las pantallas
 * donde el valor ya fue validado por la lógica de la vista (sesión, selección).
 */
export function requerir<T>(valor: null | T | undefined, nombre = 'valor'): T {
  if (valor === null || valor === undefined) {
    throw new Error(`Falta ${nombre}`);
  }
  return valor;
}
