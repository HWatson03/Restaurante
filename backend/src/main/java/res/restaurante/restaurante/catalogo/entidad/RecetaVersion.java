package res.restaurante.restaurante.catalogo.entidad;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import res.restaurante.restaurante.config.audit.AuditableEntity;

@Entity @Table(name = "recetas_versiones") @Getter @NoArgsConstructor(access = AccessLevel.PROTECTED)
public class RecetaVersion extends AuditableEntity {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) @Column(name = "id_receta_version") private Long idRecetaVersion;
    @Column(name = "id_producto", nullable = false) private Long idProducto;
    @Column(name = "id_variante_producto") private Long idVarianteProducto;
    @Column(name = "numero_version", nullable = false) private int numeroVersion;
    @Column(length = 2000) private String instrucciones;
    public RecetaVersion(Long idProducto, Long idVarianteProducto, int numeroVersion, String instrucciones) {
        this.idProducto = idProducto; this.idVarianteProducto = idVarianteProducto;
        this.numeroVersion = numeroVersion; this.instrucciones = instrucciones;
    }
}
