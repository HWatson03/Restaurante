/**
 * Caja: sesiones, depósitos/retiros, categorías y gastos.
 * Backend: `CajaController` (`/api/v1/caja`). Las escrituras exigen `Idempotency-Key`.
 */
import { requestClient } from '#/api/request';
import { nuevaClaveIdempotencia } from '#/utils/idempotencia';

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

export interface PagoPorMetodo {
  metodo: string;
  monto: number;
}

export interface Resumen {
  cantidadVentas: number;
  depositos: number;
  devolucionesEfectivo: number;
  efectivoEsperado: number;
  estado: string;
  fondoInicial: number;
  gastosEfectivo: number;
  idSesion: number;
  retiros: number;
  retirosCustodia: number;
  ventasEfectivo: number;
  ventasPorMetodo: PagoPorMetodo[];
}

export interface Turno {
  custodiaPendiente: Custodia | null;
  sesionAbierta: null | SesionCaja;
}

/**
 * Clave de idempotencia nueva. Genérela al abrir el formulario y reutilícela
 * en cada reintento de la misma operación; así un doble clic o un timeout no duplica el movimiento.
 */
export const nuevaClave = nuevaClaveIdempotencia;

const cabecera = (clave: string) => ({
  headers: { 'Idempotency-Key': clave },
});

const base = (idSucursal: number) => `/v1/caja/sucursales/${idSucursal}`;

export const listarSesiones = (idSucursal: number) =>
  requestClient.get<SesionCaja[]>(`${base(idSucursal)}/sesiones`);

export const obtenerSesion = (idSucursal: number, idSesion: number) =>
  requestClient.get<SesionCaja>(`${base(idSucursal)}/sesiones/${idSesion}`);

export const obtenerTurno = (idSucursal: number) =>
  requestClient.get<Turno>(`${base(idSucursal)}/turno`);

export const obtenerResumen = (idSucursal: number, idSesion: number) =>
  requestClient.get<Resumen>(`${base(idSucursal)}/sesiones/${idSesion}/resumen`);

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
  clave: string = nuevaClave(),
) =>
  requestClient.post<MovimientoCaja>(
    `${base(idSucursal)}/sesiones/${idSesion}/depositos`,
    body,
    cabecera(clave),
  );

export const registrarRetiro = (
  idSucursal: number,
  idSesion: number,
  body: { monto: number; referencia: string },
  clave: string = nuevaClave(),
) =>
  requestClient.post<MovimientoCaja>(
    `${base(idSucursal)}/sesiones/${idSesion}/retiros`,
    body,
    cabecera(clave),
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
  clave: string = nuevaClave(),
) =>
  requestClient.post<Gasto>(
    `${base(idSucursal)}/sesiones/${idSesion}/gastos`,
    body,
    cabecera(clave),
  );

export const corregirGasto = (
  idSucursal: number,
  idGasto: number,
  motivo: string,
  clave: string = nuevaClave(),
) =>
  requestClient.post<Gasto>(
    `${base(idSucursal)}/gastos/${idGasto}/corregir`,
    { motivo },
    cabecera(clave),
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
  clave: string = nuevaClave(),
) =>
  requestClient.post<Custodia>(
    `${base(idSucursal)}/sesiones/${idSesion}/custodias/${idCustodia}/entregas`,
    body,
    cabecera(clave),
  );
