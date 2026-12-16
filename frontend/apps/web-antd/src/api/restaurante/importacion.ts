/**
 * Importación masiva desde Excel (menú, variantes, recetas y stock inicial).
 * Backend: `ReportesController` (`/api/v1/reportes`). Permiso: `menu.editar`.
 * El servidor valida todo antes de escribir: si hay errores, no aplica nada.
 */
import { requestClient } from '#/api/request';

export interface ResultadoImportacion {
  errores: string[];
  productos: number;
  stocks: number;
  aplicado: boolean;
  variantes: number;
}

export const descargarPlantillaImportacion = () =>
  requestClient.get<Blob>('/v1/reportes/plantilla-importacion', {
    responseType: 'blob',
  });

export const importarExcel = (idSucursal: number, archivo: File) => {
  const formulario = new FormData();
  formulario.append('archivo', archivo);
  return requestClient.post<ResultadoImportacion>(
    '/v1/reportes/importar',
    formulario,
    { params: { idSucursal } },
  );
};
