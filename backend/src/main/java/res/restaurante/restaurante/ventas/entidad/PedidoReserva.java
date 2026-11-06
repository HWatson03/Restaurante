package res.restaurante.restaurante.ventas.entidad;

import java.math.BigDecimal;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity @Table(name="pedido_reservas") @Getter @NoArgsConstructor(access=AccessLevel.PROTECTED)
public class PedidoReserva {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) @Column(name="id_pedido_reserva") private Long idPedidoReserva;
    @Column(name="id_pedido",nullable=false) private Long idPedido;
    @Column(name="id_producto",nullable=false) private Long idProducto;
    @Column(name="id_reserva_inventario",nullable=false) private Long idReservaInventario;
    @Column(nullable=false,precision=18,scale=6) private BigDecimal cantidad;
    @Column(nullable=false) private int revision;
    public PedidoReserva(Long order,Long product,Long reservation,BigDecimal quantity,int revision){idPedido=order;idProducto=product;idReservaInventario=reservation;cantidad=quantity;this.revision=revision;}
}
