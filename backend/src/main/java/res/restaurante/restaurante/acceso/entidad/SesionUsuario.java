package res.restaurante.restaurante.acceso.entidad;

import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import res.restaurante.restaurante.config.audit.AuditableEntity;

@Entity
@Table(name = "sesiones_usuario")
public class SesionUsuario extends AuditableEntity {
    @Id
    @Column(name = "id_sesion_usuario", nullable = false, updatable = false)
    private UUID idSesionUsuario;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_usuario", nullable = false)
    private Usuario usuario;

    @Column(name = "token_refresh_hash", nullable = false, length = 100, unique = true)
    private String tokenRefreshHash;

    @Column(name = "fecha_ultima_actividad", nullable = false)
    private java.time.Instant fechaUltimaActividad;
    @Column(name = "fecha_expiracion", nullable = false)
    private java.time.Instant fechaExpiracion;
    @Column(name = "fecha_revocacion")
    private java.time.Instant fechaRevocacion;

    protected SesionUsuario() {
    }

    public SesionUsuario(UUID idSesionUsuario, Usuario usuario, String tokenRefreshHash,
                         java.time.Instant fechaCreacion, java.time.Instant fechaExpiracion) {
        this.idSesionUsuario = idSesionUsuario;
        this.usuario = usuario;
        this.tokenRefreshHash = tokenRefreshHash;
        this.fechaUltimaActividad = fechaCreacion;
        this.fechaExpiracion = fechaExpiracion;
    }

    public UUID getIdSesionUsuario() {
        return idSesionUsuario;
    }

    public String getTokenRefreshHash() {
        return tokenRefreshHash;
    }

    public java.time.Instant getFechaExpiracion() {
        return fechaExpiracion;
    }

    public java.time.Instant getFechaRevocacion() {
        return fechaRevocacion;
    }

    public void revocar(java.time.Instant momento) {
        fechaRevocacion = momento;
    }
}
