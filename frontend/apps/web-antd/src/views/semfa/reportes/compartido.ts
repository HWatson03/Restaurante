import type { InjectionKey, Ref } from 'vue';

import type {
  EstadoResultado,
  PdfResultados,
  ResultadosCalificacion,
  ResultadosCategoria,
  ResultadosProyecto,
} from '#/api/resultados';

import { normalizarTexto } from '#/utils/formato';

/** Lo que la pantalla de reportes comparte con sus pestañas para pedir PDF. */
export interface ContextoPdf {
  /** Clave del PDF que se está generando (para el spinner del botón). */
  generando: Ref<string | undefined>;
  pedir: (clave: string, pdf: PdfResultados, nombre: string, abrir: boolean) => Promise<void>;
}

export const CONTEXTO_PDF: InjectionKey<ContextoPdf> = Symbol('semfa-reportes-pdf');

export const ESTADOS: Record<EstadoResultado, { clase: string; texto: string }> = {
  COMPLETO: { clase: 'semfa-estado--ok', texto: 'Completa' },
  EN_PROCESO: { clase: 'semfa-estado--proceso', texto: 'En evaluación' },
  SIN_INICIAR: { clase: 'semfa-estado--pendiente', texto: 'Sin iniciar' },
  SIN_JURADOS: { clase: 'semfa-estado--error', texto: 'Sin jurados' },
};

/** Dos decimales, o «—». */
export function fmt(valor: null | number | undefined) {
  return valor === null || valor === undefined ? '—' : valor.toFixed(2);
}

/** Sin decimales si es entero (máximos y puntajes de criterio). */
export function fmtCorto(valor: null | number | undefined) {
  if (valor === null || valor === undefined) return '—';
  return Number.isInteger(valor) ? String(valor) : String(Math.round(valor * 100) / 100);
}

export function calificacionDe(p: ResultadosProyecto, idJurado: number): ResultadosCalificacion | undefined {
  return p.calificaciones.find((c) => c.idJurado === idJurado);
}

export function notaCriterio(
  cal: ResultadosCalificacion | undefined,
  idRubrica: number,
  idCriterio: number,
): number | undefined {
  return cal?.rubricas.find((r) => r.idRubrica === idRubrica)?.criterios[String(idCriterio)];
}

export function subtotalRubrica(cal: ResultadosCalificacion | undefined, idRubrica: number): number | undefined {
  return cal?.rubricas.find((r) => r.idRubrica === idRubrica)?.subtotal;
}

export function promedio(valores: number[]): null | number {
  return valores.length === 0 ? null : valores.reduce((a, b) => a + b, 0) / valores.length;
}

/** «J1», «J2»… según el orden de los jurados de la categoría (el mismo de los PDF). */
export function codigoJurado(cat: ResultadosCategoria, idJurado: number) {
  return `J${cat.jurados.findIndex((j) => j.idJurado === idJurado) + 1}`;
}

/** Nombre de archivo sin tildes ni espacios. */
export function archivo(...partes: (null | string | undefined)[]) {
  const base = partes
    .filter(Boolean)
    .map((p) => normalizarTexto(p).replaceAll(/[^a-z0-9]+/g, '-'))
    .join('-')
    .replaceAll(/^-+|-+$/g, '');
  return `${base.slice(0, 90) || 'reporte'}.pdf`;
}
