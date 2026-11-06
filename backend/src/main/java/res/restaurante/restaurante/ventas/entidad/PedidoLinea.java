package res.restaurante.restaurante.ventas.entidad;

import java.math.BigDecimal;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import res.restaurante.restaurante.config.audit.AuditableEntity;

@Entity @Table(name="pedido_lineas") @Getter @NoArgsConstructor(access=AccessLevel.PROTECTED)
public class PedidoLinea extends AuditableEntity {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) @Column(name="id_pedido_linea") private Long idPedidoLinea;
    @Column(name="id_pedido",nullable=false) private Long idPedido;
    @Column(name="id_producto",nullable=false) private Long idProducto;
    @Column(name="id_variante_producto",nullable=false) private Long idVarianteProducto;
    @Column(name="nombre_producto",nullable=false,length=160) private String nombreProducto;
    @Column(name="nombre_variante",nullable=false,length=100) private String nombreVariante;
    @Column(nullable=false,precision=18,scale=6) private BigDecimal cantidad;
    @Column(name="precio_unitario",nullable=false,precision=18,scale=2) private BigDecimal precioUnitario;
    @Column(name="importe_total",nullable=false,precision=18,scale=2) private BigDecimal importeTotal;
    @Column(name="id_receta_version") private Long idRecetaVersion;
    public PedidoLinea(Long order,Long product,Long variant,String name,String variantName,BigDecimal quantity,BigDecimal price,BigDecimal total,Long recipe){
        idPedido=order;idProducto=product;idVarianteProducto=variant;nombreProducto=name;nombreVariante=variantName;cantidad=quantity;precioUnitario=price;importeTotal=total;idRecetaVersion=recipe;
    }
}
