import { requestClient } from '#/api/request';

export interface Pieza {
  cantidad: number;
  idProducto: number;
  tamano: string;
}
export interface Existencia {
  id_pieza: number;
  id_producto: number;
  id_tanda: number;
  inicio: string;
  estimada: null | string;
  libres: number;
  lista: null | string;
  nombre: string;
  reservadas: number;
  revisar: boolean;
  tamano: string;
}
export interface Pendiente {
  canal: 'DELIVERY' | 'SALON';
  cantidad: number;
  creado: string;
  id_despacho: number;
  id_producto: number;
  id_tanda: number;
  id_venta: null | number;
  lista: null | string;
  nombre: string;
  nombre_referencia: string;
  numero_orden: null | number;
  para_llevar: boolean;
  tamano: string;
}
export interface Componente {
  cantidad: number;
  id_producto: number;
  id_variante_producto: number;
  nombre: string;
  tamano: string;
}
export interface Plantilla {
  cantidad: number;
  id_producto: number;
  nombre: string;
  origen: number;
}
export interface EstadoCocina {
  articulos: number[];
  composicion: Componente[];
  consumos: { beneficiario: string; cantidad: number; nombre: string; tipo: string }[];
  existencias: Existencia[];
  movimientos: {
    contado: null | number;
    detalle: string;
    esperado: null | number;
    fecha_creacion: string;
    id_usuario: number;
    motivo: string;
    nombre: string;
    tipo: string;
  }[];
  pendientes: Pendiente[];
  plantillas: Plantilla[];
}
export type Accion = 'cancelar' | 'clasificar' | 'composicion' | 'conteo' | 'despiece' | 'entregar' | 'ingreso' | 'lista' | 'plantilla' | 'reserva' | 'tanda';
export interface Operacion {
  canal?: string;
  cantidad?: number;
  esperado?: number;
  idDespacho?: number;
  idPieza?: number;
  idProducto?: number;
  idTanda?: number;
  idVarianteProducto?: number;
  minutos?: number;
  motivo?: string;
  nombre?: string;
  paraLlevar?: boolean;
  piezas?: Pieza[];
}
const base = (id: number) => `/v1/cocina/sucursales/${id}`;
export const estadoCocina = (id: number) => requestClient.get<EstadoCocina>(base(id));
export const registrarCocina = (id: number, accion: Accion, body: Operacion, clave: string) =>
  requestClient.post<{ idDespacho: null | number; idOperacion: number }>(
    `${base(id)}/${accion}`,body,{headers:{'Idempotency-Key':clave}},
  );
