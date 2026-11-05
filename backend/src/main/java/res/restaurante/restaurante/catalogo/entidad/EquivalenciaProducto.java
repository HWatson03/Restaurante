package res.restaurante.restaurante.catalogo.entidad;

import java.math.BigDecimal;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import res.restaurante.restaurante.config.audit.AuditableEntity;

@Entity @Table(name = "equivalencias_producto") @Getter @NoArgsConstructor(access = AccessLevel.PROTECTED)
public class EquivalenciaProducto extends AuditableEntity {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) @Column(name = "id_equivalencia_producto") private Long idEquivalenciaProducto;
    @Column(name = "id_producto", nullable = false) private Long idProducto;
    @Column(name = "id_unidad_presentacion", nullable = false) private Long idUnidadPresentacion;
    @Column(name = "factor_base", nullable = false, precision = 18, scale = 6) private BigDecimal factorBase;
    @Column(length = 160) private String descripcion;
    @Column(nullable = false) private boolean activa = true;
    public EquivalenciaProducto(Long idProducto, Long idUnidadPresentacion, BigDecimal factorBase, String descripcion) {
        this.idProducto = idProducto; this.idUnidadPresentacion = idUnidadPresentacion;
        this.factorBase = factorBase; this.descripcion = descripcion;
    }
    public void actualizar(BigDecimal factorBase, String descripcion) { this.factorBase = factorBase; this.descripcion = descripcion; }
    public void archivar() { activa = false; }
}
