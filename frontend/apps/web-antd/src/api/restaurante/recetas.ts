/**
 * Recetas por plato o variante. Backend: `CatalogoController` (`/api/v1/catalogo/productos/{id}/recetas`).
 * Cada guardado crea una versión nueva; las anteriores quedan como historial.
 */
import { requestClient } from '#/api/request';

export interface ComponenteReceta {
  cantidad: number;
  idProductoInsumo: number;
  idUnidadMedida: null | number;
  nombreInsumo: string;
  orden: number;
  unidad: string;
}

export interface Receta {
  componentes: ComponenteReceta[];
  fechaCreacion: string;
  idProducto: number;
  idRecetaVersion: number;
  idVarianteProducto: null | number;
  instrucciones: null | string;
  numeroVersion: number;
}

export interface ComponenteSolicitud {
  cantidad: number;
  idProductoInsumo: number;
}

export interface RecetaSolicitud {
  componentes: ComponenteSolicitud[];
  idVarianteProducto: null | number;
  instrucciones: null | string;
}

/** Historial de versiones; la primera es la vigente (orden descendente). */
export const listarRecetas = (
  idSucursal: number,
  idProducto: number,
  idVarianteProducto?: number,
) =>
  requestClient.get<Receta[]>(
    `/v1/catalogo/productos/${idProducto}/recetas`,
    { params: { idSucursal, idVarianteProducto } },
  );

export const crearVersionReceta = (
  idSucursal: number,
  idProducto: number,
  body: RecetaSolicitud,
) =>
  requestClient.post<Receta>(
    `/v1/catalogo/productos/${idProducto}/recetas`,
    body,
    { params: { idSucursal } },
  );
