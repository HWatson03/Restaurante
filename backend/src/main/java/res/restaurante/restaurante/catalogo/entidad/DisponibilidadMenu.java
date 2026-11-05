package res.restaurante.restaurante.catalogo.entidad;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import res.restaurante.restaurante.config.audit.AuditableEntity;

@Entity @Table(name = "disponibilidad_menu") @Getter @NoArgsConstructor(access = AccessLevel.PROTECTED)
public class DisponibilidadMenu extends AuditableEntity {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) @Column(name = "id_disponibilidad_menu") private Long idDisponibilidadMenu;
    @Column(name = "id_producto") private Long idProducto;
    @Column(name = "id_variante_producto") private Long idVarianteProducto;
    @Column(nullable = false) private boolean agotado;
    @Column(length = 240) private String motivo;
    public DisponibilidadMenu(Long idProducto, Long idVarianteProducto, boolean agotado, String motivo) {
        this.idProducto = idProducto; this.idVarianteProducto = idVarianteProducto;
        this.agotado = agotado; this.motivo = motivo;
    }
    public void actualizar(boolean agotado, String motivo) {
        this.agotado = agotado; this.motivo = motivo;
    }
}
