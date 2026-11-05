package res.restaurante.restaurante.acceso.entidad;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import res.restaurante.restaurante.config.audit.AuditableEntity;

@Entity
@Table(name = "usuarios")
public class Usuario extends AuditableEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_usuario")
    private Long idUsuario;

    @Column(name = "nombre_usuario", nullable = false, length = 80, unique = true)
    private String nombreUsuario;

    @Column(name = "nombre_completo", nullable = false, length = 160)
    private String nombreCompleto;

    @Column(name = "password_hash", nullable = false, length = 100)
    private String passwordHash;

    @Column(name = "activo", nullable = false)
    private boolean activo = true;

    @Column(name = "debe_cambiar_password", nullable = false)
    private boolean debeCambiarPassword;

    @Column(name = "version_seguridad", nullable = false)
    private long versionSeguridad;

    protected Usuario() {
    }

    public Usuario(String nombreUsuario, String nombreCompleto, String passwordHash, boolean debeCambiarPassword) {
        this.nombreUsuario = nombreUsuario;
        this.nombreCompleto = nombreCompleto;
        this.passwordHash = passwordHash;
        this.debeCambiarPassword = debeCambiarPassword;
    }

    public Long getIdUsuario() {
        return idUsuario;
    }

    public String getNombreUsuario() {
        return nombreUsuario;
    }

    public String getNombreCompleto() {
        return nombreCompleto;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public boolean isActivo() {
        return activo;
    }

    public boolean isDebeCambiarPassword() {
        return debeCambiarPassword;
    }

    public long getVersionSeguridad() {
        return versionSeguridad;
    }

    public void actualizarPassword(String hash) {
        passwordHash = hash;
        debeCambiarPassword = false;
        versionSeguridad++;
    }

    public void restablecerPassword(String hash) {
        passwordHash = hash;
        debeCambiarPassword = true;
        versionSeguridad++;
    }

    public void setActivo(boolean activo) {
        this.activo = activo;
        versionSeguridad++;
    }
}
