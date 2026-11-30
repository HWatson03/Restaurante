import type { EscalaCriterio, EscalaForm, NivelEscala } from '#/api/rubricas-criterio';

/**
 * Escala de un criterio mientras se edita en un formulario. `modo`:
 *  - `numeros`: de `minimo` a `maximo`, de `paso` en `paso` (1 = enteros).
 *  - `niveles`: niveles con su descripción (p. ej. 5 «Mínima», …, 25 «Disruptivo»);
 *    con `soloNiveles` el jurado solo elige uno, si no puede afinar con `paso`.
 */
export interface EscalaEdicion {
  maximo: number | undefined;
  minimo: number | undefined;
  modo: 'niveles' | 'numeros';
  niveles: { clave: number; descripcion: string; puntos: number | undefined }[];
  paso: number;
  soloNiveles: boolean;
}

let clave = 1;
export const nuevaClave = () => clave++;

export const PASOS = [
  { etiqueta: 'Enteros', valor: 1 },
  { etiqueta: '0,5', valor: 0.5 },
  { etiqueta: '0,1', valor: 0.1 },
];

/** Como se califica hoy (bandas, danza): enteros de 1 al máximo. */
export function escalaPorDefecto(maximo = 10): EscalaEdicion {
  return { maximo, minimo: 1, modo: 'numeros', niveles: [], paso: 1, soloNiveles: false };
}

/** La escala guardada de un criterio, para editarla. */
export function escalaDesde(e: EscalaCriterio | undefined, porcentaje: number): EscalaEdicion {
  if (!e || e.heredada) return escalaPorDefecto(porcentaje);
  return {
    maximo: e.maximo,
    minimo: e.minimo,
    modo: e.niveles.length > 0 ? 'niveles' : 'numeros',
    niveles: e.niveles.map((n) => ({ clave: nuevaClave(), descripcion: n.descripcion ?? '', puntos: n.puntos })),
    paso: e.paso,
    soloNiveles: e.soloNiveles,
  };
}

export function copiarEscala(e: EscalaEdicion): EscalaEdicion {
  return { ...e, niveles: e.niveles.map((n) => ({ ...n, clave: nuevaClave() })) };
}

function nivelesValidos(e: EscalaEdicion): NivelEscala[] {
  return e.niveles
    .filter((n) => n.puntos !== undefined && n.puntos !== null)
    .map((n) => ({ descripcion: n.descripcion.trim() || null, puntos: Number(n.puntos) }))
    .sort((a, b) => a.puntos - b.puntos);
}

/** Puntaje máximo efectivo: el mayor nivel o el máximo numérico. */
export function maximoDe(e: EscalaEdicion): number {
  if (e.modo === 'niveles') {
    const n = nivelesValidos(e);
    return n.length > 0 ? Math.ceil(n.at(-1)!.puntos) : 0;
  }
  return Number(e.maximo) || 0;
}

/** Lo que va al backend (`RubricaCriterioRequest`). */
export function aFormulario(e: EscalaEdicion): EscalaForm & { porcentaje: number } {
  const niveles = e.modo === 'niveles' ? nivelesValidos(e) : [];
  return {
    niveles,
    paso: e.paso,
    porcentaje: maximoDe(e),
    puntajeMinimo: niveles.length > 0 ? niveles[0]!.puntos : Number.isFinite(Number(e.minimo)) ? Number(e.minimo) : 1,
    soloNiveles: niveles.length > 0 && e.soloNiveles,
  };
}

/** Número con coma decimal y sin ceros sobrantes: 17,5 · 20. */
export function formatearPuntos(valor: null | number | undefined): string {
  if (valor === null || valor === undefined || Number.isNaN(valor)) return '—';
  return valor.toLocaleString('es', { maximumFractionDigits: 2 });
}

/** «1–10 · enteros», «0–20 · de 0,5 en 0,5», «5 niveles (5–25)». */
export function resumenEscala(e: Pick<EscalaCriterio, 'maximo' | 'minimo' | 'niveles' | 'paso' | 'soloNiveles'>): string {
  const rango = `${formatearPuntos(e.minimo)}–${formatearPuntos(e.maximo)}`;
  if (e.niveles.length > 0) {
    return `${e.niveles.length} niveles (${rango})${e.soloNiveles ? '' : e.paso === 1 ? ' · enteros' : ` · de ${formatearPuntos(e.paso)} en ${formatearPuntos(e.paso)}`}`;
  }
  return `${rango} · ${e.paso === 1 ? 'enteros' : `de ${formatearPuntos(e.paso)} en ${formatearPuntos(e.paso)}`}`;
}

export function resumenEdicion(e: EscalaEdicion): string {
  const f = aFormulario(e);
  return resumenEscala({ maximo: f.porcentaje, minimo: f.puntajeMinimo, niveles: f.niveles, paso: f.paso, soloNiveles: f.soloNiveles });
}

/** Error de la escala (o vacío): rango, niveles repetidos, etc. */
export function errorEscala(e: EscalaEdicion): string {
  if (e.modo === 'niveles') {
    const n = nivelesValidos(e);
    if (n.length < 2) return 'Defina al menos 2 niveles con sus puntos.';
    if (n.length > 10) return 'Máximo 10 niveles.';
    if (new Set(n.map((x) => x.puntos)).size !== n.length) return 'Dos niveles tienen los mismos puntos.';
    if (n.some((x) => x.puntos < 0 || x.puntos > 100)) return 'Los puntos de cada nivel van de 0 a 100.';
    return '';
  }
  const max = Number(e.maximo);
  const min = Number(e.minimo);
  if (!max || max < 1 || max > 100) return 'El máximo va de 1 a 100.';
  if (Number.isNaN(min) || min < 0 || min >= max) return 'El mínimo debe ser 0 o más y menor que el máximo.';
  return '';
}

/**
 * «Pegar niveles»: una línea por nivel, con los puntos al inicio o al final
 * (copiar la tabla de una convocatoria da «Mínima innovación. → 5»).
 */
export function leerNivelesPegados(texto: string): EscalaEdicion['niveles'] {
  const salida: EscalaEdicion['niveles'] = [];
  for (const linea of texto.split(/\r?\n/)) {
    const celdas = linea
      .split(/\t|\|/)
      .map((c) => c.replaceAll('`', '').replaceAll(/\s+/g, ' ').trim())
      .filter(Boolean);
    if (celdas.length === 0 || /^[-:\s]+$/.test(celdas.join(''))) continue;
    const numero = (c: string | undefined) => (c && /^\d+([.,]\d+)?$/.test(c) ? Number(c.replace(',', '.')) : undefined);
    let puntos = numero(celdas[0]);
    let descripcion = celdas.slice(1).join(' ');
    if (puntos === undefined) {
      puntos = numero(celdas.at(-1));
      descripcion = celdas.slice(0, -1).join(' ');
    }
    if (puntos === undefined) {
      // «Mínima innovación 5» (sin separador): número al final de la línea.
      const m = /^(.*?)[\s.:-]+(\d+(?:[.,]\d+)?)$/.exec(celdas.join(' '));
      if (!m) continue;
      descripcion = m[1]!.trim();
      puntos = Number(m[2]!.replace(',', '.'));
    }
    salida.push({ clave: nuevaClave(), descripcion, puntos });
  }
  return salida;
}
