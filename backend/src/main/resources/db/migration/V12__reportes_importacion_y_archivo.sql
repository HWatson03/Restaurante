DROP INDEX uq_productos_sucursal_nombre;
CREATE UNIQUE INDEX uq_productos_sucursal_tipo_nombre
    ON productos_catalogo(id_sucursal, tipo, lower(nombre)) WHERE NOT archivado;

ALTER TABLE sesiones_caja ADD COLUMN archivado BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE ventas ADD COLUMN archivado BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE devoluciones ADD COLUMN archivado BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE gastos ADD COLUMN archivado BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE consumos_internos ADD COLUMN archivado BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE movimientos_inventario ADD COLUMN archivado BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE movimientos_caja ADD COLUMN archivado BOOLEAN NOT NULL DEFAULT FALSE;

CREATE INDEX ix_sesiones_caja_archivo ON sesiones_caja(id_sucursal, fecha_apertura) WHERE NOT archivado;
CREATE INDEX ix_ventas_archivo ON ventas(id_sucursal, fecha_operativa) WHERE NOT archivado;
CREATE INDEX ix_devoluciones_archivo ON devoluciones(id_sucursal, fecha_devolucion) WHERE NOT archivado;
CREATE INDEX ix_gastos_archivo ON gastos(id_sucursal, fecha_creacion) WHERE NOT archivado;
CREATE INDEX ix_consumos_internos_archivo ON consumos_internos(id_sucursal, fecha_consumo) WHERE NOT archivado;
CREATE INDEX ix_movimientos_inventario_archivo ON movimientos_inventario(id_sucursal, fecha_creacion) WHERE NOT archivado;
CREATE INDEX ix_movimientos_caja_archivo ON movimientos_caja(id_sesion_caja) WHERE NOT archivado;

CREATE FUNCTION archivar_historial_antiguo() RETURNS BIGINT AS $$
DECLARE afectados BIGINT := 0;
DECLARE filas BIGINT;
BEGIN
    UPDATE ventas SET archivado=TRUE WHERE NOT archivado AND fecha_operativa < (CURRENT_DATE - INTERVAL '1 year')::date;
    GET DIAGNOSTICS filas = ROW_COUNT; afectados := afectados + filas;
    UPDATE devoluciones SET archivado=TRUE WHERE NOT archivado AND fecha_devolucion < now() - INTERVAL '1 year';
    GET DIAGNOSTICS filas = ROW_COUNT; afectados := afectados + filas;
    UPDATE gastos SET archivado=TRUE WHERE NOT archivado AND fecha_creacion < now() - INTERVAL '1 year';
    GET DIAGNOSTICS filas = ROW_COUNT; afectados := afectados + filas;
    UPDATE consumos_internos SET archivado=TRUE WHERE NOT archivado AND fecha_consumo < now() - INTERVAL '1 year';
    GET DIAGNOSTICS filas = ROW_COUNT; afectados := afectados + filas;
    UPDATE sesiones_caja SET archivado=TRUE WHERE NOT archivado AND estado='CERRADA' AND fecha_cierre < now() - INTERVAL '1 year';
    GET DIAGNOSTICS filas = ROW_COUNT; afectados := afectados + filas;
    UPDATE movimientos_inventario SET archivado=TRUE WHERE NOT archivado AND fecha_creacion < now() - INTERVAL '1 year';
    GET DIAGNOSTICS filas = ROW_COUNT; afectados := afectados + filas;
    UPDATE movimientos_caja SET archivado=TRUE WHERE NOT archivado AND id_sesion_caja IN
        (SELECT id_sesion_caja FROM sesiones_caja WHERE archivado);
    GET DIAGNOSTICS filas = ROW_COUNT; afectados := afectados + filas;
    RETURN afectados;
END;
$$ LANGUAGE plpgsql;
