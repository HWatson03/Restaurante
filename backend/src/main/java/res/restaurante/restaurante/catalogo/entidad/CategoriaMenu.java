package res.restaurante.restaurante.catalogo.entidad;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import res.restaurante.restaurante.config.audit.AuditableEntity;

@Entity @Table(name = "categorias_menu") @Getter @NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CategoriaMenu extends AuditableEntity {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) @Column(name = "id_categoria_menu") private Long idCategoriaMenu;
    @Column(name = "id_sucursal", nullable = false) private Long idSucursal;
    @Column(nullable = false, length = 100) private String nombre;
    @Column(length = 240) private String descripcion;
    @Column(nullable = false) private boolean activa = true;
    public CategoriaMenu(Long idSucursal, String nombre, String descripcion) {
        this.idSucursal = idSucursal; this.nombre = nombre; this.descripcion = descripcion;
    }
    public void actualizar(String nombre, String descripcion) { this.nombre = nombre; this.descripcion = descripcion; }
    public void archivar() { this.activa = false; }
}
