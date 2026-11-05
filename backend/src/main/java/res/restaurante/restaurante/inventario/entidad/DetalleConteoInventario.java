package res.restaurante.restaurante.inventario.entidad;

import java.math.BigDecimal;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import res.restaurante.restaurante.config.audit.AuditableEntity;

@Entity @Table(name="detalle_conteo_inventario") @Getter @NoArgsConstructor(access=AccessLevel.PROTECTED)
public class DetalleConteoInventario extends AuditableEntity {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) @Column(name="id_detalle_conteo_inventario") private Long idDetalleConteoInventario;
    @Column(name="id_conteo_inventario",nullable=false) private Long idConteoInventario;
    @Column(name="id_producto",nullable=false) private Long idProducto;
    @Column(name="cantidad_sistema",nullable=false,precision=18,scale=6) private BigDecimal cantidadSistema;
    @Column(name="cantidad_contada",precision=18,scale=6) private BigDecimal cantidadContada;
    public DetalleConteoInventario(Long conteo,Long producto,BigDecimal sistema){idConteoInventario=conteo;idProducto=producto;cantidadSistema=sistema;}
    public void contar(BigDecimal cantidad){cantidadContada=cantidad;}
}
