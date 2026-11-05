package res.restaurante.restaurante.caja.entidad;

import java.util.UUID;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import res.restaurante.restaurante.config.audit.AuditableEntity;

@Entity
@Table(name = "comprobantes_gasto")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ComprobanteGasto extends AuditableEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_comprobante_gasto")
    private Long idComprobanteGasto;
    @Column(name = "id_gasto", nullable = false)
    private Long idGasto;
    @Column(name = "tipo_contenido", nullable = false, length = 40)
    private String tipoContenido = "image/webp";
    @Column(nullable = false, columnDefinition = "bytea")
    private byte[] contenido;
    @Column(name = "tamano_bytes", nullable = false)
    private long tamanoBytes;
    @Column(name = "clave_almacenamiento", nullable = false, unique = true)
    private UUID claveAlmacenamiento = UUID.randomUUID();
    public ComprobanteGasto(Long expense, byte[] data) {
        idGasto = expense;
        contenido = data;
        tamanoBytes = data.length;
    }
}
