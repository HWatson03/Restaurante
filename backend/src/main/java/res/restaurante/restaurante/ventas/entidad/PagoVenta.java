package res.restaurante.restaurante.ventas.entidad;

import java.math.BigDecimal;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import res.restaurante.restaurante.config.audit.AuditableEntity;

@Entity @Table(name="pagos_venta") @Getter @NoArgsConstructor(access=AccessLevel.PROTECTED)
public class PagoVenta extends AuditableEntity {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) @Column(name="id_pago_venta") private Long idPagoVenta;
    @Column(name="id_venta",nullable=false) private Long idVenta;
    @Column(nullable=false,length=12) private String metodo;
    @Column(nullable=false,precision=18,scale=2) private BigDecimal monto;
    @Column(name="qr_confirmado",nullable=false) private boolean qrConfirmado;
    @Column(length=160) private String referencia;
    public PagoVenta(Long sale,String method,BigDecimal amount,boolean confirmed,String reference){idVenta=sale;metodo=method;monto=amount;qrConfirmado=confirmed;referencia=reference;}
}
