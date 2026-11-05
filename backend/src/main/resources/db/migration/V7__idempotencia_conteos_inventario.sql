ALTER TABLE conteos_inventario ADD COLUMN clave_idempotencia VARCHAR(100);
CREATE UNIQUE INDEX uq_conteo_idempotencia ON conteos_inventario(id_sucursal,clave_idempotencia) WHERE clave_idempotencia IS NOT NULL;
