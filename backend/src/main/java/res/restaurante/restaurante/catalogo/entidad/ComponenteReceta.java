package res.restaurante.restaurante.catalogo.entidad;

import java.math.BigDecimal;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import res.restaurante.restaurante.config.audit.AuditableEntity;

@Entity @Table(name = "componentes_receta") @Getter @NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ComponenteReceta extends AuditableEntity {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) @Column(name = "id_componente_receta") private Long idComponenteReceta;
    @Column(name = "id_receta_version", nullable = false) private Long idRecetaVersion;
    @Column(name = "id_producto_insumo", nullable = false) private Long idProductoInsumo;
    @Column(name = "id_unidad_medida", nullable = false) private Long idUnidadMedida;
    @Column(nullable = false, precision = 18, scale = 6) private BigDecimal cantidad;
    @Column(nullable = false) private int orden;
    public ComponenteReceta(Long idRecetaVersion, Long idProductoInsumo, Long idUnidadMedida, BigDecimal cantidad, int orden) {
        this.idRecetaVersion = idRecetaVersion; this.idProductoInsumo = idProductoInsumo;
        this.idUnidadMedida = idUnidadMedida; this.cantidad = cantidad; this.orden = orden;
    }
}
