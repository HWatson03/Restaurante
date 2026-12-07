/**
 * Caja: sesiones, depósitos/retiros, categorías y gastos.
 * Backend: `CajaController` (`/api/v1/caja`). Las escrituras exigen `Idempotency-Key`.
 */
import { requestClient } from '#/api/request';

export type MetodoPagoGasto = 'EFECTIVO' | 'OTRO';

export interface SesionCaja {
  diferencia: null | number;
  diferenciaFondoAnterior: null | number;
  efectivoContado: null | number;
  efectivoEsperado: null | number;
  estado: string;
  fechaApertura: string;
  fechaCierre: null | string;
  fondoInicial: number;
  idResponsable: null | number;
  idSesion: number;
  motivoCierre: null | string;
}

export interface MovimientoCaja {
  fecha: string;
  idMovimiento: number;
  monto: number;
  referencia: null | string;
  tipo: string;
}

export interface CategoriaGasto {
  activa: boolean;
  idCategoria: number;
  nombre: string;
}

export interface Gasto {
  comprobantes: number[];
  descripcion: string;
  estado: string;
  fecha: string;
  fechaComprobante: null | string;
  idCategoria: number;
  idGasto: number;
  idProveedor: null | number;
  metodoPago: MetodoPagoGasto;
  monto: number;
}

export interface Custodia {
  estado: string;
  idCustodia: number;
  idSesionOrigen: number;
  montoPendiente: number;
}

const cabecera = () => ({
  headers: { 'Idempotency-Key': crypto.randomUUID() },
});

const base = (idSucursal: number) => `/v1/caja/sucursales/${idSucursal}`;

export const listarSesiones = (idSucursal: number) =>
  requestClient.get<SesionCaja[]>(`${base(idSucursal)}/sesiones`);

export const obtenerSesion = (idSucursal: number, idSesion: number) =>
  requestClient.get<SesionCaja>(`${base(idSucursal)}/sesiones/${idSesion}`);

export const abrirSesion = (
  idSucursal: number,
  body: {
    fondoInicial: number;
    idResponsable?: number;
    idSesionOrigen?: number;
  },
) => requestClient.post<SesionCaja>(`${base(idSucursal)}/sesiones`, body);

export const cerrarSesion = (
  idSucursal: number,
  idSesion: number,
  body: { efectivoContado: number; motivo?: string },
) =>
  requestClient.post<SesionCaja>(
    `${base(idSucursal)}/sesiones/${idSesion}/cerrar`,
    body,
  );

export const registrarDeposito = (
  idSucursal: number,
  idSesion: number,
  body: { monto: number; referencia: string },
) =>
  requestClient.post<MovimientoCaja>(
    `${base(idSucursal)}/sesiones/${idSesion}/depositos`,
    body,
    cabecera(),
  );

export const registrarRetiro = (
  idSucursal: number,
  idSesion: number,
  body: { monto: number; referencia: string },
) =>
  requestClient.post<MovimientoCaja>(
    `${base(idSucursal)}/sesiones/${idSesion}/retiros`,
    body,
    cabecera(),
  );

export const listarCategoriasGasto = (idSucursal: number) =>
  requestClient.get<CategoriaGasto[]>(`${base(idSucursal)}/categorias-gasto`);

export const crearCategoriaGasto = (idSucursal: number, nombre: string) =>
  requestClient.post<CategoriaGasto>(`${base(idSucursal)}/categorias-gasto`, {
    nombre,
  });

export const listarGastos = (idSucursal: number) =>
  requestClient.get<Gasto[]>(`${base(idSucursal)}/gastos`);

export const registrarGasto = (
  idSucursal: number,
  idSesion: number,
  body: {
    descripcion: string;
    fechaComprobante?: string;
    idCategoria: number;
    idProveedor?: number;
    metodoPago: MetodoPagoGasto;
    monto: number;
  },
) =>
  requestClient.post<Gasto>(
    `${base(idSucursal)}/sesiones/${idSesion}/gastos`,
    body,
    cabecera(),
  );

export const corregirGasto = (
  idSucursal: number,
  idGasto: number,
  motivo: string,
) =>
  requestClient.post<Gasto>(
    `${base(idSucursal)}/gastos/${idGasto}/corregir`,
    { motivo },
    cabecera(),
  );

export const listarCustodias = (idSucursal: number, idSesion: number) =>
  requestClient.get<Custodia[]>(
    `${base(idSucursal)}/sesiones/${idSesion}/custodias`,
  );

export const entregarCustodia = (
  idSucursal: number,
  idSesion: number,
  idCustodia: number,
  body: { monto: number; referencia: string },
) =>
  requestClient.post<Custodia>(
    `${base(idSucursal)}/sesiones/${idSesion}/custodias/${idCustodia}/entregas`,
    body,
    cabecera(),
  );
