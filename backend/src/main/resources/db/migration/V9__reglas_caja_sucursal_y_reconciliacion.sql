-- La operación actual tiene una sola caja física por sucursal.
DROP INDEX uq_sesion_caja_abierta_responsable;
CREATE UNIQUE INDEX uq_sesion_caja_abierta_sucursal
    ON sesiones_caja(id_sucursal)
    WHERE estado='ABIERTA';
CREATE UNIQUE INDEX uq_sesion_caja_origen_unico
    ON sesiones_caja(id_sesion_caja_origen)
    WHERE id_sesion_caja_origen IS NOT NULL;

-- Un gasto solo puede tener una corrección compensatoria.
CREATE UNIQUE INDEX uq_gasto_correccion_original
    ON gastos(id_gasto_revertido)
    WHERE id_gasto_revertido IS NOT NULL;

ALTER TABLE sesiones_caja
    ADD COLUMN motivo_cierre VARCHAR(240);

ALTER TABLE sesiones_caja
    ADD CONSTRAINT ck_sesion_caja_cierre_actor
    CHECK ((estado='ABIERTA' AND id_actor_cierre IS NULL)
        OR (estado='CERRADA' AND id_actor_cierre IS NOT NULL));

ALTER TABLE sesiones_caja
    ADD CONSTRAINT ck_sesion_caja_cierre_motivo
    CHECK (estado='ABIERTA'
        OR (diferencia_cierre=0 AND id_actor_cierre=id_responsable)
        OR motivo_cierre IS NOT NULL);

ALTER TABLE custodias_efectivo
    DROP CONSTRAINT IF EXISTS custodias_efectivo_estado_check;
ALTER TABLE custodias_efectivo
    ADD CONSTRAINT ck_custodia_efectivo_estado
    CHECK (estado IN ('PENDIENTE','ENTREGADA','ASIGNADA','ANULADA'));

ALTER TABLE gastos
    ADD CONSTRAINT fk_gasto_recepcion_inventario
    FOREIGN KEY (id_recepcion_inventario)
    REFERENCES movimientos_inventario(id_movimiento_inventario);

CREATE UNIQUE INDEX uq_categoria_gasto_nombre_normalizado
    ON categorias_gasto(id_sucursal, lower(nombre));

CREATE FUNCTION validar_movimiento_caja_sesion_abierta() RETURNS trigger AS $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM sesiones_caja
        WHERE id_sesion_caja = NEW.id_sesion_caja AND estado = 'ABIERTA'
        FOR UPDATE
    ) THEN
        RAISE EXCEPTION 'No se pueden registrar movimientos en una caja cerrada'
            USING ERRCODE = '23514';
    END IF;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_movimiento_caja_sesion_abierta
    BEFORE INSERT ON movimientos_caja
    FOR EACH ROW EXECUTE FUNCTION validar_movimiento_caja_sesion_abierta();
