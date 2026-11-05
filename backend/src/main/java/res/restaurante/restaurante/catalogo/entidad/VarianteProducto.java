package res.restaurante.restaurante.catalogo.entidad;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import res.restaurante.restaurante.config.audit.AuditableEntity;

@Entity @Table(name = "variantes_producto") @Getter @NoArgsConstructor(access = AccessLevel.PROTECTED)
public class VarianteProducto extends AuditableEntity {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) @Column(name = "id_variante_producto") private Long idVarianteProducto;
    @Column(name = "id_producto", nullable = false) private Long idProducto;
    @Column(nullable = false, length = 100) private String nombre;
    @Column(nullable = false) private boolean activa = true;
    public VarianteProducto(Long idProducto, String nombre) { this.idProducto = idProducto; this.nombre = nombre; }
    public void actualizar(String nombre) { this.nombre = nombre; }
    public void archivar() { activa = false; }
}
