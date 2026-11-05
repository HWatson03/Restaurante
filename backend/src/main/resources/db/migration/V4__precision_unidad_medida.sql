-- V3 ya se aplicó con escala NUMERIC(1,0). Cambiamos el tipo para que
-- coincida con el entero Java y mantener precisión discreta de 0 a 6.
ALTER TABLE unidades_medida
    ALTER COLUMN escala TYPE INTEGER USING escala::INTEGER;
