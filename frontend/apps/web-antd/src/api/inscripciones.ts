import { requestClient } from '#/api/request';

/**
 * `InscripcionResponse` de `com.example.proyecto.api.dto`.
 *
 * Las tres relaciones `LAZY` llegan aplanadas (id + nombre), así que la tabla y
 * el formulario no navegan objetos anidados.
 *
 * Se mandan `idActividad` e `idCategoriaActividad` por separado porque el
 * formulario tiene dos `select` distintos y `categoriaActividad` es la columna
 * que después usan el panel del jurado, los rankings y los PDF.
 */
export interface Inscripcion {
  /**
   * Evaluaciones activas. Con alguna, el backend no deja cambiar proyecto,
   * actividad ni categoría (409), y borrar la inscripción las desactiva.
   */
  evaluaciones: number;
  /**
   * Evaluaciones que debería tener: jurados asignados a su categoría × rúbricas
   * de la categoría. 0 = su categoría no tiene jurados o rúbricas.
   */
  evaluacionesEsperadas: number;
  idActividad: number;
  idCategoriaActividad: number;
  idInscripcion: number;
  idParticipante: number;
  nombreActividad: null | string;
  nombreCategoriaActividad: null | string;
  nombreParticipante: null | string;
  /** Orden de presentación en su categoría (1, 2, …); `null` si no se definió. */
  orden: null | number;
}

/**
 * Campos que edita el formulario.
 *
 * La entidad `Inscripcion` solo tiene estas tres relaciones, así que el formulario
 * es completo. Los tres `select` del legacy eran `required`.
 */
export interface InscripcionForm {
  idActividad?: number;
  idCategoriaActividad?: number;
  idInscripcion?: number;
  idParticipante?: number;
}

/** `GET /api/inscripciones` — lista las inscripciones activas. */
export async function listarInscripciones() {
  return requestClient.get<Inscripcion[]>('/inscripciones');
}

/** `GET /api/inscripciones/{id}` */
export async function obtenerInscripcion(id: number) {
  return requestClient.get<Inscripcion>(`/inscripciones/${id}`);
}

/**
 * `POST /api/inscripciones` — el backend responde 400 si falta alguna de las tres
 * relaciones, si el id enviado no existe o si la categoría es de otra actividad,
 * y 409 si el proyecto ya está inscrito en esa actividad (una inscripción por
 * proyecto y actividad: cambiar de categoría es un traslado).
 */
export async function crearInscripcion(data: InscripcionForm) {
  return requestClient.post<Inscripcion>('/inscripciones', data);
}

/**
 * `PUT /api/inscripciones/{id}` — mismos 400 y 409 que el alta, pero la fila que
 * se está editando se excluye del chequeo de duplicados, así que guardar sin
 * cambios no se rechaza a sí mismo.
 */
export async function actualizarInscripcion(id: number, data: InscripcionForm) {
  return requestClient.put<Inscripcion>(`/inscripciones/${id}`, data);
}

/**
 * `DELETE /api/inscripciones/{id}` — borrado lógico: el backend pone
 * `estado = 'X'`. No propaga a `Evaluacion`, igual que el legacy.
 */
export async function eliminarInscripcion(id: number) {
  return requestClient.delete<void>(`/inscripciones/${id}`);
}

/**
 * `POST /api/inscripciones/{id}/traslado` — cambia el proyecto de categoría dentro
 * de la misma actividad. Archiva sus evaluaciones (quedan como historial) y crea
 * una inscripción nueva, que deberá volver a ser evaluada.
 */
export async function trasladarInscripcion(id: number, idCategoriaActividad: number) {
  return requestClient.post<Inscripcion>(`/inscripciones/${id}/traslado`, {
    idCategoriaActividad,
  });
}

/**
 * `PUT /api/inscripciones/orden` — fija el orden de presentación de una categoría
 * (lo que lista la app del jurado). `idsInscripcion` debe traer todas sus
 * inscripciones activas; si no coincide (alguien la cambió), responde 409.
 */
export async function guardarOrdenPresentacion(idCategoriaActividad: number, idsInscripcion: number[]) {
  return requestClient.put<void>('/inscripciones/orden', {
    idCategoriaActividad,
    inscripciones: idsInscripcion,
  });
}
