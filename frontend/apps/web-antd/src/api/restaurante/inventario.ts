/**
 * Inventario: saldos, movimientos, entradas, mermas, ajustes, reservas, conteos y alertas.
 * Backend: `InventarioController` (`/api/v1/inventario`). Las operaciones de escritura
 * exigen cabecera `Idempotency-Key`; se genera una por envío.
 */
import { requestClient } from '#/api/request';
import { nuevaClaveIdempotencia } from '#/utils/idempotencia';

export interface Saldo {
  disponible: number;
  idProducto: number;
  idSucursal: number;
  reservado: number;
  saldoFisico: number;
  vencido: number;
}

export interface Movimiento {
  cantidad: number;
  fechaMovimiento: string;
  idLoteInventario: null | number;
  idMovimientoInventario: number;
  idProducto: number;
  motivo: null | string;
  referencia: null | string;
  tipo: string;
}

export interface Alerta {
  cantidad: null | number;
  fechaVencimiento: null | string;
  idProducto: number;
  mensaje: string;
  nombreProducto: string;
  tipo: string;
}

export interface Conteo {
  detalles: DetalleConteo[];
  estado: string;
  fechaCierre: null | string;
  fechaInicio: string;
  idConteoInventario: number;
  motivo: string;
}

export interface DetalleConteo {
  cantidadContada: null | number;
  cantidadSistema: number;
  diferencia: null | number;
  idProducto: number;
}

/** Cabecera de idempotencia para cada envío de escritura. */
const idempotencia = (clave = nuevaClaveIdempotencia()) => ({
  headers: { 'Idempotency-Key': clave },
});

const base = (idSucursal: number, idProducto: number) =>
  `/v1/inventario/sucursales/${idSucursal}/articulos/${idProducto}`;

export const obtenerSaldo = (idSucursal: number, idProducto: number) =>
  requestClient.get<Saldo>(`${base(idSucursal, idProducto)}/saldo`);

export const listarMovimientos = (idSucursal: number, idProducto: number) =>
  requestClient.get<Movimiento[]>(
    `${base(idSucursal, idProducto)}/movimientos`,
  );

export const stockInicial = (
  idSucursal: number,
  idProducto: number,
  body: {
    cantidad: number;
    codigoLoteExterno?: string;
    fechaVencimiento?: string;
    referencia?: string;
  },
) =>
  requestClient.post<Movimiento>(
    `${base(idSucursal, idProducto)}/stock-inicial`,
    body,
    idempotencia(),
  );

export const registrarEntrada = (
  idSucursal: number,
  idProducto: number,
  body: {
    cantidad: number;
    codigoLoteExterno?: string;
    fechaVencimiento?: string;
    referencia?: string;
  },
  clave?: string,
) =>
  requestClient.post<Movimiento>(
    `${base(idSucursal, idProducto)}/entradas`,
    body,
    idempotencia(clave),
  );

export const registrarMerma = (
  idSucursal: number,
  idProducto: number,
  body: { cantidad: number; motivo: string; referencia: string },
  clave?: string,
) =>
  requestClient.post<Movimiento[]>(
    `${base(idSucursal, idProducto)}/mermas`,
    body,
    idempotencia(clave),
  );

export const registrarAjuste = (
  idSucursal: number,
  idProducto: number,
  body: {
    cantidad: number;
    incrementar: boolean;
    motivo: string;
    referencia: string;
  },
  clave?: string,
) =>
  requestClient.post<Movimiento[]>(
    `${base(idSucursal, idProducto)}/ajustes`,
    body,
    idempotencia(clave),
  );

export const revertirMovimiento = (
  idSucursal: number,
  idMovimiento: number,
  motivo: string,
) =>
  requestClient.post<Movimiento>(
    `/v1/inventario/sucursales/${idSucursal}/movimientos/${idMovimiento}/revertir`,
    { motivo },
  );

export const fijarStockMinimo = (
  idSucursal: number,
  idProducto: number,
  cantidadMinima: number,
) =>
  requestClient.put<{ cantidadMinima: number }>(
    `${base(idSucursal, idProducto)}/stock-minimo`,
    { cantidadMinima },
  );

export const listarAlertas = (idSucursal: number) =>
  requestClient.get<Alerta[]>(
    `/v1/inventario/sucursales/${idSucursal}/alertas`,
  );

export const iniciarConteo = (
  idSucursal: number,
  body: { idProductos: number[]; motivo: string },
  clave?: string,
) =>
  requestClient.post<Conteo>(
    `/v1/inventario/sucursales/${idSucursal}/conteos`,
    body,
    idempotencia(clave),
  );

export const contarArticulo = (
  idSucursal: number,
  idConteo: number,
  idProducto: number,
  cantidadContada: number,
) =>
  requestClient.put<Conteo>(
    `/v1/inventario/sucursales/${idSucursal}/conteos/${idConteo}/articulos/${idProducto}`,
    { cantidadContada },
  );

export const confirmarConteo = (idSucursal: number, idConteo: number) =>
  requestClient.post<Conteo>(
    `/v1/inventario/sucursales/${idSucursal}/conteos/${idConteo}/confirmar`,
  );

export const cancelarConteo = (idSucursal: number, idConteo: number) =>
  requestClient.post<Conteo>(
    `/v1/inventario/sucursales/${idSucursal}/conteos/${idConteo}/cancelar`,
  );
