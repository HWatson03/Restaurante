/**
 * Ventas: pedidos (POS), cobro, devoluciones y consumos internos.
 * Backend: `VentaController` (`/api/v1/ventas/sucursales/{idSucursal}`).
 * Las escrituras exigen `Idempotency-Key`; se genera una por envío.
 */
import { requestClient } from '#/api/request';

export type CanalVenta = 'DELIVERY' | 'SALON';
export type MetodoPago = 'EFECTIVO' | 'QR';
export type TipoConsumo = 'CORTESIA' | 'INSUMO' | 'PERSONAL';

export interface LineaPedido {
  cantidad: number;
  idProducto: number;
  idVarianteProducto: number;
}

export interface Linea {
  cantidad: number;
  idProducto: number;
  idRecetaVersion: null | number;
  idVarianteProducto: number;
  importeTotal: number;
  precioUnitario: number;
  producto: string;
  variante: string;
}

export interface Pedido {
  canal: CanalVenta;
  estado: string;
  fechaExpiracionReserva: null | string;
  idPedido: number;
  importeTotal: number;
  lineas: Linea[];
  reservas: unknown[];
}

export interface PagoVenta {
  metodo: MetodoPago;
  monto: number;
  qrConfirmado: boolean;
  referencia: null | string;
}

export interface Venta {
  fechaCobro: string;
  fechaOperativa: string;
  idPedido: number;
  idVenta: number;
  importeTotal: number;
  lineas: Linea[];
  numeroOrden: number;
  pagos: PagoVenta[];
}

export interface ConsumoInterno {
  beneficiario: null | string;
  cantidad: number;
  idConsumoInterno: number;
  idProducto: number;
  motivo: string;
  tipo: TipoConsumo;
}

export interface DevolucionLinea {
  cantidad: number;
  condicion: string;
  importe: number;
  producto: string;
  repuestoStock: boolean;
  variante: string;
}

export interface Devolucion {
  idDevolucion: number;
  idVenta: number;
  importeTotal: number;
  lineas: DevolucionLinea[];
  motivo: string;
}

const cabecera = () => ({
  headers: { 'Idempotency-Key': crypto.randomUUID() },
});

const base = (idSucursal: number) => `/v1/ventas/sucursales/${idSucursal}`;

export const crearPedido = (
  idSucursal: number,
  canal: CanalVenta,
  lineas: LineaPedido[],
) =>
  requestClient.post<Pedido>(
    `${base(idSucursal)}/pedidos`,
    { canal, lineas },
    cabecera(),
  );

export const editarPedido = (
  idSucursal: number,
  idPedido: number,
  lineas: LineaPedido[],
) =>
  requestClient.put<Pedido>(
    `${base(idSucursal)}/pedidos/${idPedido}`,
    { lineas },
    cabecera(),
  );

export const obtenerPedido = (idSucursal: number, idPedido: number) =>
  requestClient.get<Pedido>(`${base(idSucursal)}/pedidos/${idPedido}`);

export const cobrarPedido = (
  idSucursal: number,
  idPedido: number,
  pagos: {
    metodo: MetodoPago;
    monto: number;
    qrConfirmado?: boolean;
    referencia?: string;
  }[],
) =>
  requestClient.post<Venta>(
    `${base(idSucursal)}/pedidos/${idPedido}/cobrar`,
    { pagos },
    cabecera(),
  );

export const obtenerVenta = (idSucursal: number, idVenta: number) =>
  requestClient.get<Venta>(`${base(idSucursal)}/ventas/${idVenta}`);

export const devolverVenta = (
  idSucursal: number,
  idVenta: number,
  body: {
    lineas: {
      cantidad: number;
      condicion: string;
      idProducto: number;
      idVarianteProducto: number;
    }[];
    motivo: string;
  },
) =>
  requestClient.post<Devolucion>(
    `${base(idSucursal)}/ventas/${idVenta}/devoluciones`,
    body,
    cabecera(),
  );

export const registrarConsumoInterno = (
  idSucursal: number,
  body: {
    beneficiario?: string;
    cantidad: number;
    idProducto: number;
    idVarianteProducto?: number;
    motivo: string;
    tipo: TipoConsumo;
  },
) =>
  requestClient.post<ConsumoInterno>(
    `${base(idSucursal)}/consumos-internos`,
    body,
    cabecera(),
  );

/** Comprobante de la venta en texto plano (`text/plain`). */
export const comprobanteVenta = (idSucursal: number, idVenta: number) =>
  requestClient.get<string>(
    `${base(idSucursal)}/ventas/${idVenta}/comprobante`,
    {
      responseType: 'text',
    },
  );
