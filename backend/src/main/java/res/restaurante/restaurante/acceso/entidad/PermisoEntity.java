package res.restaurante.restaurante.acceso.entidad;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import res.restaurante.restaurante.config.audit.AuditableEntity;

@Entity
@Table(name = "permisos")
public class PermisoEntity extends AuditableEntity {
    @Id
    @Column(name = "codigo", length = 100)
    private String codigo;
    @Column(name = "modulo", nullable = false, length = 60)
    private String modulo;
    @Column(name = "nombre", nullable = false, length = 120)
    private String nombre;
    @Column(name = "descripcion", nullable = false, length = 240)
    private String descripcion;

    protected PermisoEntity() {
    }

    public String getCodigo() {
        return codigo;
    }

    public String getModulo() {
        return modulo;
    }

    public String getNombre() {
        return nombre;
    }

    public String getDescripcion() {
        return descripcion;
    }
}
