import { expect, it } from 'vitest';

import { prepararPapel, textoTicket } from './ticket';

it('preserva el comprobante original sin recalcular importes', () => {
  const texto = 'VENTA\nQR: 23.50\nCambio: 0\n';
  expect(textoTicket({ texto, tipo: 'comprobante' })).toBe(texto);
  expect(textoTicket({ texto: '   ', tipo: 'reserva' })).toBe('');
});

it('separa la comanda de pagos y conserva observaciones', () => {
  const linea = { cantidad: 2, descripcion: 'Combo', observacion: 'Sin salsa', precio: 120 };
  const comanda = { lineas: [linea], orden: 7, tipo: 'comanda' } as const;
  expect(textoTicket(comanda)).toContain('2 × Combo\n  • Sin salsa');
  expect(textoTicket(comanda)).not.toContain('120');
  expect(textoTicket({ ...comanda, lineas: [] })).toBe('');
  expect(textoTicket({ ...comanda, lineas: [{ ...linea, cantidad: 0 }] })).toBe('');
});

it('trata nombres como texto y reemplaza el ticket al reimprimir', () => {
  const doc = document.implementation.createHTMLDocument();
  prepararPapel(doc, '<img src=x>', 58, 'Reserva');
  expect(doc.body.textContent).toBe('<img src=x>');
  expect(doc.querySelector('img')).toBeNull();
  expect(doc.head.textContent).toContain('58mm');
  prepararPapel(doc, 'Otra ficha', 80, 'Venta');
  expect(doc.body.textContent).toBe('Otra ficha');
  expect(doc.head.textContent).toContain('80mm');
  expect(doc.querySelectorAll('pre')).toHaveLength(1);
});
