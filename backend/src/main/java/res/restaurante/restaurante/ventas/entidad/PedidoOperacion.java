package res.restaurante.restaurante.ventas.entidad;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import res.restaurante.restaurante.config.audit.AuditableEntity;

@Entity @Table(name="pedido_operaciones") @Getter @NoArgsConstructor(access=AccessLevel.PROTECTED)
public class PedidoOperacion extends AuditableEntity {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) @Column(name="id_pedido_operacion") private Long idPedidoOperacion;
    @Column(name="id_sucursal",nullable=false) private Long idSucursal;
    @Column(name="id_pedido",nullable=false) private Long idPedido;
    @Column(name="clave_idempotencia",nullable=false,length=100) private String claveIdempotencia;
    @Column(nullable=false,length=16) private String tipo="EDICION";
    @Column(name="huella_contenido",nullable=false,length=64) private String huellaContenido;
    public PedidoOperacion(Long branch,Long order,String key,String fingerprint){idSucursal=branch;idPedido=order;claveIdempotencia=key;huellaContenido=fingerprint;}
}
