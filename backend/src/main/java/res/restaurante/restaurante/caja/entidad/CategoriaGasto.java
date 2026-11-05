package res.restaurante.restaurante.caja.entidad;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import res.restaurante.restaurante.config.audit.AuditableEntity;

@Entity
@Table(name = "categorias_gasto")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CategoriaGasto extends AuditableEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_categoria_gasto")
    private Long idCategoriaGasto;
    @Column(name = "id_sucursal", nullable = false)
    private Long idSucursal;
    @Column(nullable = false, length = 100)
    private String nombre;
    @Column(nullable = false)
    private boolean activa = true;

    public CategoriaGasto(Long branch, String name) {
        idSucursal = branch;
        nombre = name;
    }
}
