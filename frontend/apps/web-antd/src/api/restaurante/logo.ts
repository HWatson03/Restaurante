import { requestClient } from '#/api/request';

export const obtenerLogo = () =>
  requestClient.get<Blob>('/v1/restaurante/logo', { responseType: 'blob' });

export const subirLogo = (archivo: File, clave: string) => {
  const datos = new FormData();
  datos.append('archivo', archivo);
  return requestClient.put<void>('/v1/restaurante/logo', datos, {
    headers: { 'Content-Type': 'multipart/form-data', 'Idempotency-Key': clave },
  });
};

export const quitarLogo = (clave: string) =>
  requestClient.delete<void>('/v1/restaurante/logo', {
    headers: { 'Idempotency-Key': clave },
  });
