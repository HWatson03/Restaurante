export interface AvisoApi {
  clave?: string;
  mensaje?: string;
  /** Las advertencias permanecen abiertas por defecto; los demás avisos duran 5 segundos. */
  persistente?: boolean;
  tipo: 'error' | 'success' | 'warning';
  titulo: string;
}

type PresentadorAviso = (aviso: AvisoApi) => void;

let presentador: PresentadorAviso | undefined;
const pendientes = new Map<string, AvisoApi>();

export function claveAvisoApi(aviso: AvisoApi) {
  return `api:${aviso.tipo}:${aviso.clave ?? `${aviso.titulo}:${aviso.mensaje ?? ''}`}`;
}

export function notificarExito(titulo: string, clave: string, mensaje?: string) {
  notificarApi({ clave, mensaje, tipo: 'success', titulo });
}

/** Conserva los avisos que lleguen antes de montar el proveedor con el tema de la aplicación. */
export function notificarApi(aviso: AvisoApi) {
  if (presentador) {
    presentador(aviso);
  } else {
    pendientes.set(claveAvisoApi(aviso), aviso);
  }
}

export function registrarNotificacionesApi(mostrar: PresentadorAviso) {
  presentador = mostrar;
  for (const aviso of pendientes.values()) mostrar(aviso);
  pendientes.clear();
  return () => {
    if (presentador === mostrar) presentador = undefined;
  };
}
