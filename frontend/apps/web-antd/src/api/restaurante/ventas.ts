/**
 * Ventas: pedidos (POS), cobro, devoluciones y consumos internos.
 * Backend: `VentaController` (`/api/v1/ventas/sucursales/{idSucursal}`).
 * Las escrituras exigen `Idempotency-Key`; se genera una por envío.
 */
import { requestClient } from '#/api/request';
import { nuevaClaveIdempotencia } from '#/utils/idempotencia';

export type CanalVenta = 'DELIVERY' | 'SALON';
export type MetodoPago = 'EFECTIVO' | 'QR';
export type TipoConsumo = 'CORTESIA' | 'DUENO' | 'INSUMO' | 'PERSONAL';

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
  nombreReferencia: null | string;
  paraLlevar: boolean;
  canal: CanalVenta;
  cajaAbierta: boolean;
  cambio: null | number;
  efectivoRecibido: null | number;
  revisionPago: number;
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

const cabecera = (clave: string = nuevaClaveIdempotencia()) => ({
  headers: { 'Idempotency-Key': clave },
});

const base = (idSucursal: number) => `/v1/ventas/sucursales/${idSucursal}`;

export const crearPedido = (
  idSucursal: number,
  canal: CanalVenta,
  lineas: LineaPedido[],
  clave?: string,
) =>
  requestClient.post<Pedido>(
    `${base(idSucursal)}/pedidos`,
    { canal, lineas },
    cabecera(clave),
  );

export const editarPedido = (
  idSucursal: number,
  idPedido: number,
  lineas: LineaPedido[],
  clave?: string,
) =>
  requestClient.put<Pedido>(
    `${base(idSucursal)}/pedidos/${idPedido}`,
    { lineas },
    cabecera(clave),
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
  efectivoRecibido: number | undefined,
  clave: string,
  despacho: {
    idDespacho?: number;
    nombreReferencia: string;
    paraLlevar: boolean;
    tamanoConfirmado: boolean;
  },
) =>
  requestClient.post<Venta>(
    `${base(idSucursal)}/pedidos/${idPedido}/cobrar`,
    { ...despacho, efectivoRecibido, pagos },
    cabecera(clave),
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
  clave?: string,
) =>
  requestClient.post<Devolucion>(
    `${base(idSucursal)}/ventas/${idVenta}/devoluciones`,
    body,
    cabecera(clave),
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
  clave: string,
) =>
  requestClient.post<ConsumoInterno>(
    `${base(idSucursal)}/consumos-internos`,
    body,
    cabecera(clave),
  );

/** Comprobante de la venta en texto plano (`text/plain`). */
export const comprobanteVenta = (idSucursal: number, idVenta: number) =>
  requestClient.get<string>(
    `${base(idSucursal)}/ventas/${idVenta}/comprobante`,
    {
      responseType: 'text',
    },
  );

export type VentaTurno = Pick<Venta, 'fechaCobro' | 'idVenta' | 'importeTotal' | 'numeroOrden'>;

export const ventasTurno = (idSucursal: number) =>
  requestClient.get<VentaTurno[]>(`${base(idSucursal)}/ventas/turno`);

export const corregirPago = (
  idSucursal: number,
  idVenta: number,
  datos: {
    efectivoRecibido?: number;
    metodo: MetodoPago;
    motivo: string;
    qrConfirmado: boolean;
    revisionPago: number;
  },
  clave: string,
) => requestClient.post<Venta>(
  `${base(idSucursal)}/ventas/${idVenta}/correcciones-pago`, datos, cabecera(clave),
);

export const consumoPedido = (
  idSucursal: number,
  lineas: (LineaPedido & {beneficiario:string; motivo:string; tipo:TipoConsumo})[],
  clave: string,
) => requestClient.post<ConsumoInterno[]>(
  `${base(idSucursal)}/consumos-internos/pedido`,lineas,cabecera(clave),
);
