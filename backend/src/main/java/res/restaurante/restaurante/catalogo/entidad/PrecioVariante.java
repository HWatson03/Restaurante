package res.restaurante.restaurante.catalogo.entidad;

import java.math.BigDecimal;
import java.time.Instant;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import res.restaurante.restaurante.config.audit.AuditableEntity;

@Entity @Table(name = "precios_variante") @Getter @NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PrecioVariante extends AuditableEntity {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) @Column(name = "id_precio_variante") private Long idPrecioVariante;
    @Column(name = "id_variante_producto", nullable = false) private Long idVarianteProducto;
    @Column(nullable = false, length = 12) private String canal;
    @Column(nullable = false, precision = 12, scale = 2) private BigDecimal importe;
    @Column(name = "vigente_desde", nullable = false, updatable = false) private Instant vigenteDesde;
    @Column(name = "vigente_hasta") private Instant vigenteHasta;
    public PrecioVariante(Long idVarianteProducto, String canal, BigDecimal importe) {
        this.idVarianteProducto = idVarianteProducto; this.canal = canal; this.importe = importe;
        this.vigenteDesde = Instant.now();
    }
    public void cerrar(Instant momento) { vigenteHasta = momento; }
}
