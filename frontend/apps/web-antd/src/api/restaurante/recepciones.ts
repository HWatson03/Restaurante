import { requestClient } from '#/api/request';

export interface LineaRecepcion {
  idProducto: number;
  motivo?: string;
  observada: number;
  recibida: number;
  tamano?: string;
}

export interface DetalleRecepcion {
  apta: number;
  despiezable: boolean;
  idDetalle: number;
  idProducto: number;
  motivo: null | string;
  nombreProducto: string;
  observada: number;
  recibida: number;
  tamano: null | string;
}

export interface Recepcion {
  cantidadOrigen: null | number;
  detalles: DetalleRecepcion[];
  fecha: string;
  idDetalleOrigen: null | number;
  idRecepcion: number;
  recibidoPor: string;
}

export interface SolicitudRecepcion {
  cantidadOrigen?: number;
  idDetalleOrigen?: number;
  lineas: LineaRecepcion[];
}

export interface FiltrosRecepciones {
  articulos: string[];
  busqueda: string;
  observada?: boolean;
  responsables: string[];
}

export interface OpcionesFiltrosRecepciones {
  articulos: string[];
  observaciones: boolean[];
  responsables: string[];
}

const ruta = (idSucursal: number) => `/v1/inventario/sucursales/${idSucursal}/recepciones`;

function parametrosFiltros(filtros?: FiltrosRecepciones) {
  const params = new URLSearchParams();
  if (!filtros) return params;
  if (filtros.busqueda) params.set('busqueda', filtros.busqueda);
  if (filtros.observada !== undefined) params.set('observada', String(filtros.observada));
  for (const articulo of filtros.articulos) params.append('articulo', articulo);
  for (const responsable of filtros.responsables) params.append('responsable', responsable);
  return params;
}

export function listarRecepciones(idSucursal: number, pagina: number, filtros?: FiltrosRecepciones) {
  const params = parametrosFiltros(filtros);
  params.set('pagina', String(pagina));
  return requestClient.get<Recepcion[]>(ruta(idSucursal), { params });
}

export function opcionesFiltrosRecepciones(idSucursal: number, filtros: FiltrosRecepciones) {
  return requestClient.get<OpcionesFiltrosRecepciones>(`${ruta(idSucursal)}/filtros`, {
    params: parametrosFiltros(filtros),
  });
}

export function registrarRecepcion(
  idSucursal: number,
  body: SolicitudRecepcion,
  clave: string,
) {
  return requestClient.post<Recepcion>(ruta(idSucursal), body, {
    headers: { 'Idempotency-Key': clave },
  });
}
