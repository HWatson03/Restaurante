/**
 * Reportes e informes. Backend: `ReportesController` (`/api/v1/reportes`).
 * Las fechas viajan como `yyyy-MM-dd`.
 */
import { requestClient } from '#/api/request';

export interface FiltroReporte {
  desde: string;
  hasta: string;
  idResponsable?: number;
  idSesionCaja?: number;
  idSucursal: number;
}

export interface Informe<T> {
  filas: T[];
  filtro: FiltroReporte;
  generadoEn: string;
  idAutor: number;
}

export interface VentaDia {
  cantidadVentas: number;
  devoluciones: number;
  fechaOperativa: string;
  idSesionCaja: number;
  pagosEfectivo: number;
  pagosQr: number;
  reembolsosEfectivo: number;
  ventasBrutas: number;
  ventasNetas: number;
}

export interface PagoMetodo {
  metodo: string;
  monto: number;
}

export interface CajaVista {
  apertura: string;
  cierre: null | string;
  devoluciones: number;
  diferencia: null | number;
  efectivoContado: null | number;
  efectivoEsperado: null | number;
  fondoInicial: number;
  gastos: number;
  idResponsable: null | number;
  idSesionCaja: number;
  retiros: number;
  ventasEfectivo: number;
}

export interface GastoVista {
  descripcion: string;
  estado: string;
  fecha: string;
  idSesionCaja: number;
  metodoPago: string;
  monto: number;
}

export interface Existencia {
  entradas: number;
  idProducto: number;
  producto: string;
  salidas: number;
  saldoFinal: number;
  saldoInicial: number;
}

export interface ConsumoVista {
  cantidad: number;
  fecha: string;
  idSesionCaja: number;
  producto: string;
  referencia: null | string;
  tipo: string;
  unidad: null | string;
}

export interface ConsumoRecetaVista {
  cantidad: number;
  fechaOperativa: string;
  idSesionCaja: number;
  insumo: string;
  plato: string;
  referencia: null | string;
}

export type TipoInforme =
  | 'cajas'
  | 'consumos'
  | 'consumos-por-plato'
  | 'existencias'
  | 'gastos'
  | 'pagos'
  | 'ventas';

export const informe = <T>(tipo: TipoInforme, filtro: FiltroReporte) => {
  const params = {
    desde: filtro.desde,
    hasta: filtro.hasta,
    idResponsable: filtro.idResponsable,
    idSesionCaja: filtro.idSesionCaja,
    idSucursal: filtro.idSucursal,
  };
  return requestClient.get<Informe<T>>(`/v1/reportes/${tipo}`, { params });
};

/** Descarga un informe en PDF o Excel como `Blob`. */
export const exportarInforme = (
  tipo: TipoInforme,
  filtro: FiltroReporte,
  formato: 'pdf' | 'xlsx',
) =>
  requestClient.get<Blob>(`/v1/reportes/${tipo}/exportar`, {
    params: {
      desde: filtro.desde,
      formato,
      hasta: filtro.hasta,
      idResponsable: filtro.idResponsable,
      idSesionCaja: filtro.idSesionCaja,
      idSucursal: filtro.idSucursal,
    },
    responseType: 'blob',
  });
