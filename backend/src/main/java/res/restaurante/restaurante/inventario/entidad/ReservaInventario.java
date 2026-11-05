package res.restaurante.restaurante.inventario.entidad;

import java.math.BigDecimal;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import res.restaurante.restaurante.config.audit.AuditableEntity;

@Entity @Table(name="reservas_inventario") @Getter @NoArgsConstructor(access=AccessLevel.PROTECTED)
public class ReservaInventario extends AuditableEntity {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) @Column(name="id_reserva_inventario") private Long idReservaInventario;
    @Column(name="id_sucursal",nullable=false) private Long idSucursal;
    @Column(name="id_producto",nullable=false) private Long idProducto;
    @Column(nullable=false,precision=18,scale=6) private BigDecimal cantidad;
    @Column(nullable=false,length=16) private String estado="ACTIVA";
    @Column(nullable=false,length=160) private String referencia;
    @Column(name="clave_idempotencia",nullable=false,length=100) private String claveIdempotencia;
    @Column(name="fecha_expiracion",nullable=false) private java.time.Instant fechaExpiracion;
    public ReservaInventario(Long sucursal, Long producto, BigDecimal cantidad, String referencia,
            String clave, java.time.Instant expira) {
        idSucursal=sucursal; idProducto=producto; this.cantidad=cantidad; this.referencia=referencia;
        claveIdempotencia=clave; fechaExpiracion=expira;
    }
    public void transicionar(String estado) { this.estado=estado; }
}
