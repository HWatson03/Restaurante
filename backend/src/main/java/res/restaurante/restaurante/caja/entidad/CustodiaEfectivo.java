package res.restaurante.restaurante.caja.entidad;
import java.math.BigDecimal;
import java.time.Instant;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import res.restaurante.restaurante.config.audit.AuditableEntity;
@Entity @Table(name="custodias_efectivo") @Getter @NoArgsConstructor(access=AccessLevel.PROTECTED)
public class CustodiaEfectivo extends AuditableEntity {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) @Column(name="id_custodia_efectivo") private Long idCustodiaEfectivo;
    @Column(name="id_sesion_caja",nullable=false) private Long idSesionCaja;
    @Column(name="id_movimiento_caja_origen",nullable=false) private Long idMovimientoCajaOrigen;
    @Column(name="monto_original",nullable=false,precision=18,scale=2) private BigDecimal montoOriginal;
    @Column(name="saldo_pendiente",nullable=false,precision=18,scale=2) private BigDecimal saldoPendiente;
    @Column(name="saldo_entregado",nullable=false,precision=18,scale=2) private BigDecimal saldoEntregado=BigDecimal.ZERO;
    @Column(nullable=false,length=16) private String estado="PENDIENTE";
    @Column(name="id_sesion_caja_siguiente") private Long idSesionCajaSiguiente;
    public CustodiaEfectivo(Long session,Long movement,BigDecimal amount){idSesionCaja=session;idMovimientoCajaOrigen=movement;montoOriginal=amount;saldoPendiente=amount;}
    public void entregar(BigDecimal amount){saldoPendiente=saldoPendiente.subtract(amount);saldoEntregado=saldoEntregado.add(amount);if(saldoPendiente.signum()==0)estado="ENTREGADA";}
    public void asignarSiguienteSesion(Long id){idSesionCajaSiguiente=id;estado="ASIGNADA";}
}
