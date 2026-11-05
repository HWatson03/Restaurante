package res.restaurante.restaurante.acceso.entidad;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import res.restaurante.restaurante.config.audit.AuditableEntity;

@Entity
@Table(name = "asignaciones_usuario_sucursal")
public class AsignacionUsuarioSucursal extends AuditableEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_asignacion_usuario_sucursal")
    private Long idAsignacionUsuarioSucursal;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_usuario", nullable = false)
    private Usuario usuario;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_sucursal", nullable = false)
    private Sucursal sucursal;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_rol", nullable = false)
    private Rol rol;

    @Column(name = "es_sucursal_operativa", nullable = false)
    private boolean sucursalOperativa;

    @Column(name = "activa", nullable = false)
    private boolean activa = true;

    protected AsignacionUsuarioSucursal() {
    }

    public Long getIdAsignacionUsuarioSucursal() {
        return idAsignacionUsuarioSucursal;
    }

    public Usuario getUsuario() {
        return usuario;
    }

    public Sucursal getSucursal() {
        return sucursal;
    }

    public Rol getRol() {
        return rol;
    }

    public boolean isSucursalOperativa() {
        return sucursalOperativa;
    }

    public boolean isActiva() {
        return activa;
    }
}
