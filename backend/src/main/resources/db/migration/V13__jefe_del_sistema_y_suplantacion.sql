-- V13: rol "Jefe del sistema" (único, irrevocable, no asignable a otros) y permiso usuarios.suplantar.
-- Las reglas de irrevocabilidad viven en la base: aunque el código falle, nadie puede quitar,
-- duplicar ni desactivar el rol de jefe.

INSERT INTO roles (nombre, descripcion, protegido) VALUES
('Jefe del sistema', 'Titular del sistema. Rol único, irrevocable y no asignable a otros usuarios.', TRUE);

INSERT INTO permisos (codigo, modulo, nombre, descripcion) VALUES
('usuarios.suplantar', 'Usuarios y roles', 'Entrar como otro usuario',
 'Iniciar sesión como cualquier usuario sin contraseña. Exclusivo del jefe del sistema.');

-- El jefe recibe todos los permisos, incluido el nuevo.
INSERT INTO rol_permisos (id_rol, permiso_codigo)
SELECT r.id_rol, p.codigo FROM roles r CROSS JOIN permisos p WHERE r.nombre = 'Jefe del sistema';

CREATE OR REPLACE FUNCTION proteger_jefe_del_sistema() RETURNS trigger AS $$
DECLARE
    id_jefe BIGINT;
    es_jefe BOOLEAN;
BEGIN
    SELECT id_rol INTO id_jefe FROM roles WHERE nombre = 'Jefe del sistema';

    IF TG_TABLE_NAME = 'roles' THEN
        IF TG_OP = 'DELETE' AND OLD.id_rol = id_jefe THEN
            RAISE EXCEPTION 'El rol jefe del sistema es irrevocable';
        END IF;
        IF TG_OP = 'UPDATE' AND OLD.id_rol = id_jefe
           AND (NEW.nombre <> OLD.nombre OR NEW.activo <> OLD.activo) THEN
            RAISE EXCEPTION 'El rol jefe del sistema es irrevocable';
        END IF;
        RETURN COALESCE(NEW, OLD);
    END IF;

    IF TG_TABLE_NAME = 'rol_permisos' THEN
        IF TG_OP = 'DELETE' AND OLD.id_rol = id_jefe THEN
            RAISE EXCEPTION 'Los permisos del jefe del sistema son irrevocables';
        END IF;
        IF TG_OP = 'INSERT' AND NEW.permiso_codigo = 'usuarios.suplantar' AND NEW.id_rol <> id_jefe THEN
            RAISE EXCEPTION 'El permiso usuarios.suplantar es exclusivo del jefe del sistema';
        END IF;
        RETURN COALESCE(NEW, OLD);
    END IF;

    IF TG_TABLE_NAME = 'asignaciones_usuario_sucursal' THEN
        IF TG_OP IN ('UPDATE', 'DELETE') AND OLD.id_rol = id_jefe THEN
            RAISE EXCEPTION 'La asignación del jefe del sistema es irrevocable';
        END IF;
        IF TG_OP IN ('INSERT', 'UPDATE') AND NEW.id_rol = id_jefe
           AND (TG_OP = 'INSERT' OR OLD.id_rol <> id_jefe) THEN
            SELECT EXISTS (SELECT 1 FROM asignaciones_usuario_sucursal WHERE id_rol = id_jefe) INTO es_jefe;
            IF es_jefe THEN
                RAISE EXCEPTION 'Solo puede existir un jefe del sistema';
            END IF;
        END IF;
        RETURN COALESCE(NEW, OLD);
    END IF;

    IF TG_TABLE_NAME = 'usuarios' THEN
        IF TG_OP = 'UPDATE' AND OLD.activo AND NOT NEW.activo AND EXISTS (
            SELECT 1 FROM asignaciones_usuario_sucursal a
            WHERE a.id_usuario = OLD.id_usuario AND a.id_rol = id_jefe) THEN
            RAISE EXCEPTION 'El jefe del sistema no puede desactivarse';
        END IF;
        RETURN NEW;
    END IF;

    RETURN COALESCE(NEW, OLD);
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_proteger_jefe_roles
    BEFORE UPDATE OR DELETE ON roles
    FOR EACH ROW EXECUTE FUNCTION proteger_jefe_del_sistema();

CREATE TRIGGER trg_proteger_jefe_rol_permisos
    BEFORE INSERT OR DELETE ON rol_permisos
    FOR EACH ROW EXECUTE FUNCTION proteger_jefe_del_sistema();

CREATE TRIGGER trg_proteger_jefe_asignaciones
    BEFORE INSERT OR UPDATE OR DELETE ON asignaciones_usuario_sucursal
    FOR EACH ROW EXECUTE FUNCTION proteger_jefe_del_sistema();

CREATE TRIGGER trg_proteger_jefe_usuarios
    BEFORE UPDATE ON usuarios
    FOR EACH ROW EXECUTE FUNCTION proteger_jefe_del_sistema();
