"""MCP local por stdio. Solo consultas predefinidas y resultados agregados."""
import json
import os
from pathlib import Path
import subprocess
import sys

PSQL = Path(__file__).resolve().parents[1] / 'db/psql.sh'
VERSIONES = ('2025-11-25', '2025-06-18', '2025-03-26', '2024-11-05')
CONSULTAS = {
    'consultar_estado_cajas': ('reportes.consultar', 'Sesiones por estado', """
        SELECT estado, count(*) sesiones FROM sesiones_caja
        WHERE id_sucursal=:sucursal AND NOT archivado GROUP BY estado"""),
    'detectar_diferencias_caja': ('reportes.consultar', 'Cierres con diferencia', """
        SELECT count(*) cierres_con_diferencia FROM sesiones_caja
        WHERE id_sucursal=:sucursal AND NOT archivado
          AND fecha_cierre IS NOT NULL AND diferencia_cierre <> 0"""),
    'verificar_integridad_ventas': ('ventas.consultar', 'Ventas sin pedido compatible', """
        SELECT count(*) inconsistencias FROM ventas v
        WHERE v.id_sucursal=:sucursal AND NOT v.archivado AND NOT EXISTS (
          SELECT 1 FROM pedidos_borrador p WHERE p.id_pedido=v.id_pedido
          AND p.id_sucursal=v.id_sucursal AND p.id_sesion_caja=v.id_sesion_caja
          AND p.importe_total=v.importe_total)"""),
    'detectar_inconsistencias_pagos': ('ventas.consultar', 'Ventas sin pagos o con suma distinta', """
        SELECT count(*) inconsistencias FROM ventas v
        WHERE v.id_sucursal=:sucursal AND NOT v.archivado AND v.importe_total IS DISTINCT FROM
          (SELECT sum(p.monto) FROM pagos_venta p WHERE p.id_venta=v.id_venta)"""),
    'consultar_movimientos_inventario': ('inventario.consultar', 'Movimientos por tipo', """
        SELECT tipo, count(*) movimientos FROM movimientos_inventario
        WHERE id_sucursal=:sucursal AND NOT archivado GROUP BY tipo"""),
    'verificar_permisos_usuario': ('roles.administrar', 'Permisos efectivos del actor configurado', """
        SELECT codigo FROM efectivos ORDER BY codigo"""),
    'consultar_migraciones_aplicadas': (None, 'Versiones y resultado de Flyway', """
        SELECT version, success FROM flyway_schema_history ORDER BY installed_rank"""),
    'auditar_devoluciones': ('ventas.consultar', 'Devoluciones sin venta compatible o con suma de líneas distinta', """
        SELECT count(*) inconsistencias FROM devoluciones d
        WHERE d.id_sucursal=:sucursal AND NOT d.archivado AND (
          NOT EXISTS (SELECT 1 FROM ventas v WHERE v.id_venta=d.id_venta
            AND v.id_sucursal=d.id_sucursal AND v.id_sesion_caja=d.id_sesion_caja)
          OR d.importe_total IS DISTINCT FROM
            (SELECT sum(l.importe) FROM devolucion_lineas l WHERE l.id_devolucion=d.id_devolucion))""")
}

# Mantener alineado con AccesoRepository.permisosEfectivos.
ACCESO = """
WITH asignacion AS (
  SELECT a.* FROM asignaciones_usuario_sucursal a
  JOIN usuarios u USING (id_usuario)
  JOIN sucursales s USING (id_sucursal)
  WHERE a.id_usuario=:actor AND a.id_sucursal=:sucursal AND a.activa AND u.activo AND s.activa
), excepciones AS (
  SELECT permiso_codigo, efecto FROM excepciones_permiso
  JOIN asignacion USING (id_asignacion_usuario_sucursal) WHERE fecha_revocacion IS NULL
), efectivos(codigo) AS (
  SELECT permiso_codigo FROM rol_permisos JOIN asignacion USING (id_rol)
  UNION SELECT permiso_codigo FROM excepciones WHERE efecto='PERMITIR'
  EXCEPT SELECT permiso_codigo FROM excepciones WHERE efecto='DENEGAR'
)
"""


def preparar(nombre, actor, sucursal):
    permiso, _, sql = CONSULTAS[nombre]
    if not permiso:
        return sql
    for valor in (actor, sucursal):
        if not (valor.isascii() and valor.isdecimal() and len(valor) <= 19
                and 0 < int(valor) < 2**63):
            raise ValueError
    consulta = ACCESO + f"""
        SELECT CASE WHEN EXISTS (SELECT 1 FROM efectivos WHERE codigo='{permiso}')
          THEN COALESCE((SELECT json_agg(fila) FROM ({sql}) fila), '[]'::json)
          ELSE NULL END"""
    return consulta.replace(':actor', actor).replace(':sucursal', sucursal)


def consultar(nombre):
    sql = preparar(nombre, os.getenv('MCP_ID_USUARIO', ''), os.getenv('MCP_ID_SUCURSAL', ''))
    if not CONSULTAS[nombre][0]:
        sql = f"SELECT COALESCE(json_agg(fila), '[]'::json) FROM ({sql}) fila"
    proceso = subprocess.run(
        [str(PSQL), '-X', '-w', '-qAtc', sql], capture_output=True, text=True,
        check=True, timeout=10, env={**os.environ, 'PGOPTIONS':
            '-c default_transaction_read_only=on -c statement_timeout=5000 -c search_path=pg_catalog,public'})
    filas = json.loads(proceso.stdout)
    if not isinstance(filas, list):
        raise ValueError
    return filas


def responder(msg):
    def error(codigo, texto):
        return {'jsonrpc': '2.0', 'id': msg.get('id') if isinstance(msg, dict) else None,
                'error': {'code': codigo, 'message': texto}}

    if not isinstance(msg, dict) or msg.get('jsonrpc') != '2.0' or not isinstance(msg.get('method'), str):
        return error(-32600, 'Solicitud inválida')
    if 'id' not in msg:
        return None
    metodo, params = msg['method'], msg.get('params', {})
    if not isinstance(params, dict):
        return error(-32602, 'Parámetros inválidos')
    if metodo == 'initialize':
        version = params.get('protocolVersion')
        resultado = {'protocolVersion': version if version in VERSIONES else VERSIONES[0],
                     'capabilities': {'tools': {}},
                     'serverInfo': {'name': 'restaurante-operaciones', 'version': '1.0.0'}}
    elif metodo == 'ping':
        resultado = {}
    elif metodo == 'tools/list':
        resultado = {'tools': [{'name': k, 'description': descripcion,
                     'inputSchema': {'type': 'object', 'properties': {}, 'additionalProperties': False},
                     'annotations': {'readOnlyHint': True}} for k, (_, descripcion, _) in CONSULTAS.items()]}
    elif metodo == 'tools/call':
        nombre = params.get('name')
        if not isinstance(nombre, str) or nombre not in CONSULTAS or params.get('arguments', {}) != {}:
            return error(-32602, 'Herramienta o argumentos inválidos')
        try:
            texto = json.dumps(consultar(nombre), ensure_ascii=False)
            fallo = False
        except (ValueError, OSError, subprocess.SubprocessError):
            texto = 'Consulta no disponible. Comprueba configuración local, permisos y conexión.'
            fallo = True
        resultado = {'isError': fallo, 'content': [{'type': 'text', 'text': texto}]}
    else:
        return error(-32601, 'Método desconocido')
    return {'jsonrpc': '2.0', 'id': msg['id'], 'result': resultado}


if __name__ == '__main__':
    for linea in sys.stdin:
        try:
            respuesta = responder(json.loads(linea))
        except (ValueError, RecursionError):
            respuesta = {'jsonrpc': '2.0', 'id': None, 'error': {'code': -32700, 'message': 'JSON inválido'}}
        if respuesta is not None:
            print(json.dumps(respuesta), flush=True)
