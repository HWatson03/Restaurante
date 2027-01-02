/**
 * Resolución de la ruta inicial según permisos efectivos de la sucursal activa.
 *
 * Criterio (E01):
 * - Sin permisos o con perfil de gerencia/administración → `/inicio`.
 * - Cajero (cobro en ventas sin gestión de inventario) → `/ventas`.
 * - Cocinero (solo cocina como puesto operativo) → `/cocina`.
 * - Almacenero (solo inventario como puesto operativo) → `/inventario`.
 * - Múltiples puestos operativos o solo otros permisos → `/inicio` para elegir.
 */

export const RUTA_INICIO = '/inicio';

const PERMISOS_GERENCIA = [
  'reportes.consultar',
  'roles.administrar',
  'sucursales.administrar',
  'usuarios.consultar',
] as const;

export function resolverRutaInicial(permisos: readonly string[]): string {
  if (permisos.length === 0) {
    return RUTA_INICIO;
  }

  const tiene = (codigo: string) => permisos.includes(codigo);

  if (PERMISOS_GERENCIA.some(tiene)) {
    return RUTA_INICIO;
  }

  const puedeVentas = tiene('ventas.consultar');
  const puedeCobrar = puedeVentas && tiene('ventas.cobrar');
  const puedeCocina = tiene('cocina.consultar');
  const puedeInventario = tiene('inventario.consultar');

  // El cajero suele tener acceso a cocina para ver disponibilidad y pendientes,
  // pero su puesto principal sigue siendo Ventas mientras no gestione inventario.
  if (puedeCobrar && !puedeInventario) {
    return '/ventas';
  }

  const destinos: string[] = [];
  if (puedeVentas) destinos.push('/ventas');
  if (puedeCocina) destinos.push('/cocina');
  if (puedeInventario) destinos.push('/inventario');

  if (destinos.length === 1) {
    return destinos[0]!;
  }

  return RUTA_INICIO;
}
