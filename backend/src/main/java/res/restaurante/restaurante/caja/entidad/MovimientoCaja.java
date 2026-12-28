package res.restaurante.restaurante.caja.entidad;

import java.math.BigDecimal;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import res.restaurante.restaurante.config.audit.AuditableEntity;

@Entity @Table(name="movimientos_caja") @Getter @NoArgsConstructor(access=AccessLevel.PROTECTED)
public class MovimientoCaja extends AuditableEntity {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) @Column(name="id_movimiento_caja") private Long idMovimientoCaja;
    @Column(name="id_sesion_caja",nullable=false) private Long idSesionCaja;
    @Column(nullable=false,length=24) private String tipo;
    @Column(nullable=false,precision=18,scale=2) private BigDecimal monto;
    @Column(nullable=false,length=160) private String referencia;
    @Column(name="idempotency_key",nullable=false,length=100) private String idempotencyKey;
    @Column(name="id_gasto") private Long idGasto;
    @Column(name="id_venta") private Long idVenta;
    @Column(name="id_devolucion") private Long idDevolucion;
    @Column(name="id_correccion_pago") private Long idCorreccionPago;
    public void vincularCorreccion(Long idCorreccion){idCorreccionPago=idCorreccion;}
    @Column(nullable=false) private boolean archivado=false;
    public void archivar(){archivado=true;}
    public MovimientoCaja(Long session,String type,BigDecimal amount,String reference,String key){idSesionCaja=session;tipo=type;monto=amount;referencia=reference;idempotencyKey=key;}
    public MovimientoCaja(Long session,String type,BigDecimal amount,String reference,String key,Long sale){this(session,type,amount,reference,key);idVenta=sale;}
    public void vincularGasto(Long expense){idGasto=expense;}
    public void vincularVenta(Long sale){idVenta=sale;}
    public void vincularDevolucion(Long refund){idDevolucion=refund;}
}
