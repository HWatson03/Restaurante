package res.restaurante.restaurante.catalogo.entidad;

import java.util.UUID;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import res.restaurante.restaurante.config.audit.AuditableEntity;

@Entity @Table(name = "fotos_producto") @Getter @NoArgsConstructor(access = AccessLevel.PROTECTED)
public class FotoProducto extends AuditableEntity {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) @Column(name = "id_foto_producto") private Long idFotoProducto;
    @Column(name = "id_producto", nullable = false) private Long idProducto;
    @Column(name = "contenido", nullable = false, columnDefinition = "bytea") private byte[] contenido;
    @Column(name = "clave_almacenamiento", nullable = false, unique = true) private UUID claveAlmacenamiento;
    @Column(name = "tipo_contenido", nullable = false, length = 40) private String tipoContenido;
    @Column(name = "tamano_bytes", nullable = false) private long tamanoBytes;
    @Column(nullable = false) private int ancho;
    @Column(nullable = false) private int alto;
    @Column(nullable = false) private boolean vigente = true;
    public FotoProducto(Long idProducto, byte[] contenido, UUID clave, String tipo, long tamano, int ancho, int alto) {
        this.idProducto = idProducto; this.claveAlmacenamiento = clave; this.tipoContenido = tipo;
        this.contenido = contenido; this.tamanoBytes = tamano; this.ancho = ancho; this.alto = alto;
    }
    public void archivar() { vigente = false; }
}
