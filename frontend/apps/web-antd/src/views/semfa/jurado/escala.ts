import type { EstadoJurado } from '#/api/jurado';

/**
 * Escala con la que el jurado lee su calificación. El puntaje de un criterio va
 * de 1 a su máximo (≤ 10); el nivel se toma por proporción, así un criterio de 5
 * puntos usa la misma escala que uno de 10.
 */
export interface Nivel {
  /** Clases del botón elegido y de la etiqueta. */
  clase: string;
  texto: string;
}

const NIVELES: { desde: number; nivel: Nivel }[] = [
  { desde: 0.9, nivel: { clase: 'semfa-nivel--excelente', texto: 'Excelente' } },
  { desde: 0.7, nivel: { clase: 'semfa-nivel--bueno', texto: 'Bueno' } },
  { desde: 0.5, nivel: { clase: 'semfa-nivel--regular', texto: 'Regular' } },
  { desde: 0, nivel: { clase: 'semfa-nivel--deficiente', texto: 'Deficiente' } },
];

export function nivelDe(valor: null | number | undefined, maximo: number): Nivel | null {
  if (valor === null || valor === undefined || maximo <= 0) {
    return null;
  }
  const proporcion = valor / maximo;
  return (NIVELES.find((n) => proporcion >= n.desde) ?? NIVELES.at(-1)!).nivel;
}

/** Rangos de la escala para un criterio de `maximo` puntos: «9–10 Excelente»… */
export function leyendaEscala(maximo = 10) {
  const valores = Array.from({ length: maximo }, (_, i) => i + 1);
  return NIVELES.map(({ nivel }) => {
    const del = valores.filter((v) => nivelDe(v, maximo)?.texto === nivel.texto);
    if (del.length === 0) return null;
    const rango = del.length === 1 ? `${del[0]}` : `${del[0]}–${del.at(-1)}`;
    return { ...nivel, rango };
  }).filter((n) => n !== null);
}

export const ESTADOS_JURADO: Record<EstadoJurado, { clase: string; icono: string; texto: string }> = {
  EVALUADO: { clase: 'semfa-estado--ok', icono: 'lucide:circle-check', texto: 'Evaluada' },
  PARCIAL: { clase: 'semfa-estado--proceso', icono: 'lucide:circle-dot-dashed', texto: 'En curso' },
  PENDIENTE: { clase: 'semfa-estado--pendiente', icono: 'lucide:circle-dashed', texto: 'Pendiente' },
};
