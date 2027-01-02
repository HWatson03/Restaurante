export type AnchoPapel = 58 | 80;

export interface LineaComanda {
  cantidad: number | string;
  descripcion: string;
  observacion?: string;
}

export type DocumentoImpresion =
  | { texto: string; tipo: 'comprobante' | 'reserva' }
  | { lineas: readonly LineaComanda[]; orden: number; tipo: 'comanda' };

export const titulos = {
  comanda: 'Comanda de cocina',
  comprobante: 'Comprobante interno',
  reserva: 'Ficha de reserva',
};

export function textoTicket(documento: DocumentoImpresion) {
  if (documento.tipo !== 'comanda') return documento.texto.trim() ? documento.texto : '';
  const { orden, lineas } = documento;
  if (!Number.isSafeInteger(orden) || orden <= 0 || !lineas.length) return '';
  const texto = ['COMANDA DE COCINA', `Orden #${orden}`, '------------------------'];
  for (const linea of lineas) {
    const cantidad = String(linea.cantidad).trim();
    if (!/^\d+(?:[.,]\d+)?$/.test(cantidad) || !/[1-9]/.test(cantidad) || !linea.descripcion.trim()) {
      return '';
    }
    texto.push(`${cantidad} × ${linea.descripcion.trim()}`);
    if (linea.observacion?.trim()) texto.push(`  • ${linea.observacion.trim()}`);
  }
  return texto.join('\n');
}

/** Aísla el documento del CSS de impresión global de Ventas. */
export function prepararPapel(destino: Document, texto: string, ancho: AnchoPapel, titulo: string) {
  destino.documentElement.lang = 'es';
  const estilo = destino.createElement('style');
  estilo.textContent = `
    @page { margin: 0; }
    body { margin: 0; color: black; background: white; }
    pre {
      box-sizing: border-box; margin: 0; padding: 3mm;
      width: ${ancho}mm; max-width: 100%;
      white-space: pre-wrap; overflow-wrap: anywhere;
      font: ${ancho === 58 ? 8 : 10}pt/1.4 monospace;
    }
  `;
  const contenido = destino.createElement('pre');
  contenido.textContent = texto;
  destino.head.replaceChildren(estilo);
  destino.title = titulo;
  destino.body.replaceChildren(contenido);
}
