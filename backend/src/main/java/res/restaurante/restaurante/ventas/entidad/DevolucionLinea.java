package res.restaurante.restaurante.ventas.entidad;

import java.math.BigDecimal;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import res.restaurante.restaurante.config.audit.AuditableEntity;

@Entity @Table(name="devolucion_lineas") @Getter @NoArgsConstructor(access=AccessLevel.PROTECTED)
public class DevolucionLinea extends AuditableEntity {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) @Column(name="id_devolucion_linea") private Long idDevolucionLinea;
    @Column(name="id_devolucion",nullable=false) private Long idDevolucion;
    @Column(name="id_pedido_linea",nullable=false) private Long idPedidoLinea;
    @Column(name="id_producto",nullable=false) private Long idProducto;
    @Column(name="cantidad",nullable=false,precision=18,scale=6) private BigDecimal cantidad;
    @Column(name="importe",nullable=false,precision=18,scale=2) private BigDecimal importe;
    @Column(name="condicion",nullable=false,length=16) private String condicion;
    @Column(name="reponer_stock",nullable=false) private boolean reponerStock;
    public DevolucionLinea(Long refund,Long orderLine,Long product,BigDecimal quantity,BigDecimal amount,String condition,boolean restock){
        idDevolucion=refund;idPedidoLinea=orderLine;idProducto=product;cantidad=quantity;importe=amount;condicion=condition;reponerStock=restock;
    }
}
