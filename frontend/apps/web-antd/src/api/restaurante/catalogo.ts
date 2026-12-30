/**
 * Catálogo: categorías, proveedores, unidades, productos, variantes y precios.
 * Backend: `CatalogoController` (`/api/v1/catalogo`). Casi todo va por `idSucursal`.
 */
import { patch, requestClient } from '#/api/request';

import type { Pagina } from './acceso';

export type TipoProducto = 'COMBO' | 'EXTRA' | 'INSUMO' | 'PLATO' | 'PRODUCTO';
export type TipoUnidad = 'MASA' | 'OTRO' | 'UNIDAD' | 'VOLUMEN';
export type CanalPrecio = 'DELIVERY' | 'SALON';

export interface Categoria {
  activa: boolean;
  descripcion: null | string;
  idCategoriaMenu: number;
  idSucursal: number;
  nombre: string;
}

export interface Proveedor {
  activo: boolean;
  contacto: null | string;
  idProveedor: number;
  idSucursal: number;
  nombre: string;
  notas: null | string;
  telefono: null | string;
}

export interface Unidad {
  activa: boolean;
  escala: number;
  idSucursal: number;
  idUnidadMedida: number;
  nombre: string;
  simbolo: string;
  tipo: TipoUnidad;
}

export interface Precio {
  canal: CanalPrecio;
  idPrecioVariante: number;
  importe: number;
  vigenteDesde: string;
  vigenteHasta: null | string;
}

/** `CatalogoDto.Variante` */
export interface Variante {
  activa: boolean;
  agotado: boolean;
  idProducto: number;
  idVarianteProducto: number;
  nombre: string;
  precioDelivery: null | number;
  precioSalon: null | number;
}

export interface Producto {
  activo: boolean;
  agotado: boolean;
  archivado: boolean;
  descripcion: null | string;
  icono?: null | string;
  idCategoriaMenu: null | number;
  idProducto: number;
  idSucursal: number;
  idUnidadBase: null | number;
  nombre: string;
  permiteDevolucion: boolean;
  permiteReposicion: boolean;
  tipo: TipoProducto;
  variantes: Variante[];
}

export interface ProductoSolicitud {
  descripcion?: string;
  icono?: null | string;
  idCategoriaMenu?: number;
  idSucursal: number;
  idUnidadBase?: number;
  nombre: string;
  permiteDevolucion: boolean;
  permiteReposicion: boolean;
  precioDelivery?: number;
  precioSalon?: number;
  tipo: TipoProducto;
}

export interface ProductoEdicion {
  descripcion?: string;
  icono?: null | string;
  idCategoriaMenu?: number;
  idUnidadBase?: number;
  nombre: string;
  permiteDevolucion: boolean;
  permiteReposicion: boolean;
}

/* ---------- Categorías ---------- */

export const listarCategorias = (idSucursal: number) =>
  requestClient.get<Categoria[]>('/v1/catalogo/categorias', {
    params: { idSucursal },
  });

export const crearCategoria = (
  idSucursal: number,
  body: { descripcion?: string; nombre: string },
) =>
  requestClient.post<Categoria>('/v1/catalogo/categorias', body, {
    params: { idSucursal },
  });

export const editarCategoria = (
  idCategoria: number,
  idSucursal: number,
  body: { descripcion?: string; nombre: string },
) =>
  requestClient.put<Categoria>(`/v1/catalogo/categorias/${idCategoria}`, body, {
    params: { idSucursal },
  });

export const eliminarCategoria = (idCategoria: number, idSucursal: number) =>
  requestClient.delete<unknown>(`/v1/catalogo/categorias/${idCategoria}`, {
    params: { idSucursal },
  });

/* ---------- Proveedores ---------- */

export const listarProveedores = (idSucursal: number) =>
  requestClient.get<Proveedor[]>('/v1/catalogo/proveedores', {
    params: { idSucursal },
  });

export const guardarProveedor = (
  idSucursal: number,
  body: {
    contacto?: string;
    nombre: string;
    notas?: string;
    telefono?: string;
  },
  idProveedor?: number,
) =>
  idProveedor
    ? requestClient.put<Proveedor>(
        `/v1/catalogo/proveedores/${idProveedor}`,
        body,
        { params: { idSucursal } },
      )
    : requestClient.post<Proveedor>('/v1/catalogo/proveedores', body, {
        params: { idSucursal },
      });

export const eliminarProveedor = (idProveedor: number, idSucursal: number) =>
  requestClient.delete<unknown>(`/v1/catalogo/proveedores/${idProveedor}`, {
    params: { idSucursal },
  });

/* ---------- Unidades de medida ---------- */

export const listarUnidades = (idSucursal: number) =>
  requestClient.get<Unidad[]>('/v1/catalogo/unidades', {
    params: { idSucursal },
  });

export const guardarUnidad = (
  idSucursal: number,
  body: { escala: number; nombre: string; simbolo: string; tipo: TipoUnidad },
  idUnidad?: number,
) =>
  idUnidad
    ? requestClient.put<Unidad>(`/v1/catalogo/unidades/${idUnidad}`, body, {
        params: { idSucursal },
      })
    : requestClient.post<Unidad>('/v1/catalogo/unidades', body, {
        params: { idSucursal },
      });

export const eliminarUnidad = (idUnidad: number, idSucursal: number) =>
  requestClient.delete<unknown>(`/v1/catalogo/unidades/${idUnidad}`, {
    params: { idSucursal },
  });

/* ---------- Productos ---------- */

export const listarProductos = (params: {
  idSucursal: number;
  pagina: number;
  tamano: number;
}) => requestClient.get<Pagina<Producto>>('/v1/catalogo/productos', { params });

export const obtenerProducto = (idProducto: number, idSucursal: number) =>
  requestClient.get<Producto>(`/v1/catalogo/productos/${idProducto}`, {
    params: { idSucursal },
  });

export const crearProducto = (body: ProductoSolicitud) =>
  requestClient.post<Producto>('/v1/catalogo/productos', body);

export const editarProducto = (
  idProducto: number,
  idSucursal: number,
  body: ProductoEdicion,
) =>
  requestClient.put<Producto>(`/v1/catalogo/productos/${idProducto}`, body, {
    params: { idSucursal },
  });

export const cambiarActivoProducto = (
  idProducto: number,
  idSucursal: number,
  activo: boolean,
) =>
  patch<unknown>(`/v1/catalogo/productos/${idProducto}/activo`, undefined, {
    params: { activo, idSucursal },
  });

export const cambiarIconoProducto = (
  idProducto: number,
  idSucursal: number,
  icono: null | string,
) =>
  patch<void>(`/v1/catalogo/productos/${idProducto}/icono`, { icono }, {
    params: { idSucursal },
  });

export const eliminarProducto = (idProducto: number, idSucursal: number) =>
  requestClient.delete<unknown>(`/v1/catalogo/productos/${idProducto}`, {
    params: { idSucursal },
  });

export const cambiarAgotadoProducto = (
  idProducto: number,
  idSucursal: number,
  agotado: boolean,
  motivo?: string,
) =>
  patch<unknown>(
    `/v1/catalogo/productos/${idProducto}/agotado`,
    { agotado, motivo },
    { params: { idSucursal } },
  );

export const crearVariante = (
  idProducto: number,
  idSucursal: number,
  nombre: string,
) =>
  requestClient.post<Variante>(
    `/v1/catalogo/productos/${idProducto}/variantes`,
    { nombre },
    { params: { idSucursal } },
  );

export const eliminarVariante = (
  idProducto: number,
  idVariante: number,
  idSucursal: number,
) =>
  requestClient.delete<unknown>(
    `/v1/catalogo/productos/${idProducto}/variantes/${idVariante}`,
    { params: { idSucursal } },
  );

export const fijarPrecio = (
  idProducto: number,
  idVariante: number,
  idSucursal: number,
  canal: CanalPrecio,
  importe: number,
) =>
  requestClient.put<Precio>(
    `/v1/catalogo/productos/${idProducto}/variantes/${idVariante}/precio`,
    { canal, importe },
    { params: { idSucursal } },
  );

export const cambiarAgotadoVariante = (
  idProducto: number,
  idVariante: number,
  idSucursal: number,
  agotado: boolean,
  motivo?: string,
) =>
  patch<unknown>(
    `/v1/catalogo/productos/${idProducto}/variantes/${idVariante}/agotado`,
    { agotado, motivo },
    { params: { idSucursal } },
  );
