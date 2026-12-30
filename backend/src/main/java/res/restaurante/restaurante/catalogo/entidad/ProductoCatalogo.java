package res.restaurante.restaurante.catalogo.entidad;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.DynamicUpdate;
import res.restaurante.restaurante.config.audit.AuditableEntity;

@Entity @Table(name = "productos_catalogo") @DynamicUpdate @Getter @NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ProductoCatalogo extends AuditableEntity {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) @Column(name = "id_producto") private Long idProducto;
    @Column(name = "id_sucursal", nullable = false) private Long idSucursal;
    @Column(name = "id_categoria_menu") private Long idCategoriaMenu;
    @Column(name = "id_unidad_base") private Long idUnidadBase;
    @Column(nullable = false, length = 160) private String nombre;
    @Column(length = 600) private String descripcion;
    @Column(name = "icono", length = 80) private String icono;
    @Column(nullable = false, length = 20) private String tipo;
    @Column(name = "permite_devolucion", nullable = false) private boolean permiteDevolucion;
    @Column(name = "permite_reposicion", nullable = false) private boolean permiteReposicion;
    @Column(nullable = false) private boolean activo = true;
    @Column(nullable = false) private boolean archivado;
    public ProductoCatalogo(Long idSucursal, Long idCategoriaMenu, Long idUnidadBase, String nombre, String descripcion,
                            String tipo, boolean permiteDevolucion, boolean permiteReposicion) {
        this.idSucursal = idSucursal; this.idCategoriaMenu = idCategoriaMenu; this.idUnidadBase = idUnidadBase;
        this.nombre = nombre; this.descripcion = descripcion; this.tipo = tipo;
        this.permiteDevolucion = permiteDevolucion; this.permiteReposicion = permiteReposicion;
    }
    public void actualizar(Long categoria, Long unidadBase, String nombre, String descripcion,
                           boolean permiteDevolucion, boolean permiteReposicion) {
        this.idCategoriaMenu = categoria; this.idUnidadBase = unidadBase; this.nombre = nombre; this.descripcion = descripcion;
        this.permiteDevolucion = permiteDevolucion; this.permiteReposicion = permiteReposicion;
    }
    public void archivar() { archivado = true; activo = false; }
    public void cambiarIcono(String icono) { this.icono = icono; }
    public void cambiarActivo(boolean activo) { if (!archivado) this.activo = activo; }
}
