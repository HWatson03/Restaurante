import type { MetodoPago } from '#/api/restaurante/ventas';

export function calcularCobro(
  total: number,
  metodo: 'MIXTO' | MetodoPago,
  parteQr: null | number,
  recibido: null | number,
) {
  const centavos = Math.round(total * 100);
  const qr = metodo === 'QR' ? centavos : metodo === 'MIXTO' ? Math.round((parteQr ?? 0) * 100) : 0;
  const efectivo = centavos - qr;
  const cambio = efectivo === 0 ? 0 : Math.round((recibido ?? 0) * 100) - efectivo;
  const valido = Number.isSafeInteger(centavos) && centavos > 0 &&
    (metodo !== 'MIXTO' || (qr > 0 && efectivo > 0)) &&
    Number.isSafeInteger(cambio) && cambio >= 0;
  return { cambio: cambio / 100, efectivo: efectivo / 100, qr: qr / 100, valido };
}

export function nombreVariante(presa: string, tamano: string) {
  return [presa.trim(), tamano.trim()].filter(Boolean).join(' · ');
}

export function agruparVariantes<T extends { activa: boolean; nombre: string }>(variantes: T[]) {
  const grupos = new Map<string, { etiqueta: string; variante: T }[]>();
  for (const variante of variantes) {
    if (!variante.activa) continue;
    const partes = variante.nombre.split(' · ');
    const tamano = partes.length === 2 ? partes[1] ?? '' : '';
    const grupo = grupos.get(tamano) ?? [];
    grupo.push({ etiqueta: tamano ? partes[0]! : variante.nombre, variante });
    grupos.set(tamano, grupo);
  }
  return Array.from(grupos, ([tamano, opciones]) => ({ opciones, tamano }));
}
