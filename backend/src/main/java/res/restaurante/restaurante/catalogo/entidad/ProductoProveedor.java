package res.restaurante.restaurante.catalogo.entidad;

import java.io.Serializable;
import java.util.Objects;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import res.restaurante.restaurante.config.audit.AuditableEntity;

@Entity @Table(name = "producto_proveedores") @Getter @NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ProductoProveedor extends AuditableEntity {
    @EmbeddedId private IdProductoProveedor id;
    @Column(length = 100) private String referencia;
    @Column(nullable = false) private boolean activo = true;
    public ProductoProveedor(Long idProducto, Long idProveedor, String referencia) {
        this.id = new IdProductoProveedor(idProducto, idProveedor); this.referencia = referencia;
    }
    public void archivar() { activo = false; }
    public void actualizar(String referencia) { this.referencia = referencia; this.activo = true; }
    @Embeddable @Getter @NoArgsConstructor(access = AccessLevel.PROTECTED)
    public static class IdProductoProveedor implements Serializable {
        @Column(name = "id_producto") private Long idProducto;
        @Column(name = "id_proveedor") private Long idProveedor;
        public IdProductoProveedor(Long idProducto, Long idProveedor) { this.idProducto = idProducto; this.idProveedor = idProveedor; }
        @Override public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof IdProductoProveedor other)) return false;
            return Objects.equals(idProducto, other.idProducto) && Objects.equals(idProveedor, other.idProveedor);
        }
        @Override public int hashCode() { return Objects.hash(idProducto, idProveedor); }
    }
}
