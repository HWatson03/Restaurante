ALTER TABLE asignaciones_usuario_sucursal
    ADD COLUMN fecha_actualizacion TIMESTAMPTZ NOT NULL DEFAULT now(),
    ADD COLUMN id_creado_por BIGINT REFERENCES usuarios(id_usuario),
    ADD COLUMN id_actualizado_por BIGINT REFERENCES usuarios(id_usuario);
