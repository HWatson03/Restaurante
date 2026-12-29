package res.restaurante.restaurante.config.logo;

import java.time.Instant;

import org.springframework.data.annotation.LastModifiedBy;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@EntityListeners(AuditingEntityListener.class)
@Table(name = "logo_restaurante")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class LogoRestaurante {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) @Column(name = "id_logo")
    private Long idLogo;
    @Column(name = "contenido", nullable = false, columnDefinition = "bytea") private byte[] contenido;
    @Column(name = "tipo_contenido", nullable = false, length = 40) private String tipoContenido;
    @Column(name = "tamano_bytes", nullable = false) private long tamanoBytes;
    @Column(name = "ancho", nullable = false) private int ancho;
    @Column(name = "alto", nullable = false) private int alto;
    @Column(name = "clave_idempotencia", nullable = false, length = 128) private String claveIdempotencia;
    @Column(name = "huella_idempotencia", nullable = false, length = 64) private String huellaIdempotencia;
    @Column(name = "singleton", nullable = false) private boolean singleton = true;
    @Column(name = "visible", nullable = false) private boolean visible = true;

    @LastModifiedDate
    @Column(name = "fecha_actualizacion", nullable = false)
    private Instant fechaActualizacion;

    @LastModifiedBy
    @Column(name = "id_actualizado_por")
    private Long idActualizadoPor;

    public LogoRestaurante(byte[] contenido, String tipoContenido, int ancho, int alto, String clave, String huella) {
        this.contenido = contenido; this.tipoContenido = tipoContenido; this.tamanoBytes = contenido.length;
        this.ancho = ancho; this.alto = alto; this.claveIdempotencia = clave; this.huellaIdempotencia = huella;
    }
    public void reemplazar(byte[] bytes, String tipo, int nuevoAncho, int nuevoAlto, String clave, String huella) {
        contenido = bytes; tipoContenido = tipo; tamanoBytes = bytes.length; ancho = nuevoAncho; alto = nuevoAlto;
        claveIdempotencia = clave; huellaIdempotencia = huella;
        visible = true;
    }
    public void marcarEliminacion(String clave, String huella) { claveIdempotencia = clave; huellaIdempotencia = huella; visible = false; }
}
