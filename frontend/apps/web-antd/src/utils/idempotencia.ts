/** Genera una clave UUID v4 también para sesiones de desarrollo por HTTP. */
export function nuevaClaveIdempotencia(): string {
  if (typeof crypto.randomUUID === 'function') {
    return crypto.randomUUID();
  }

  const bytes = crypto.getRandomValues(new Uint8Array(16));
  const vista = new DataView(bytes.buffer);
  // Versión 4 y variante RFC 9562.
  vista.setUint8(6, (vista.getUint8(6) & 0x0f) | 0x40);
  vista.setUint8(8, (vista.getUint8(8) & 0x3f) | 0x80);

  const hex = Array.from(bytes, (byte) =>
    byte.toString(16).padStart(2, '0'),
  ).join('');
  return [
    hex.slice(0, 8),
    hex.slice(8, 12),
    hex.slice(12, 16),
    hex.slice(16, 20),
    hex.slice(20),
  ].join('-');
}
