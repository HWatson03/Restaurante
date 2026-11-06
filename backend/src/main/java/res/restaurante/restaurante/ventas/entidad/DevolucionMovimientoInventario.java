package res.restaurante.restaurante.ventas.entidad;

import java.math.BigDecimal;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import res.restaurante.restaurante.config.audit.AuditableEntity;

@Entity @Table(name="devolucion_movimientos_inventario") @Getter @NoArgsConstructor(access=AccessLevel.PROTECTED)
public class DevolucionMovimientoInventario extends AuditableEntity {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) @Column(name="id_devolucion_movimiento") private Long idDevolucionMovimiento;
    @Column(name="id_devolucion_linea",nullable=false) private Long idDevolucionLinea;
    @Column(name="id_movimiento_origen",nullable=false) private Long idMovimientoOrigen;
    @Column(name="id_movimiento_reposicion",nullable=false) private Long idMovimientoReposicion;
    @Column(name="cantidad",nullable=false,precision=18,scale=6) private BigDecimal cantidad;
    public DevolucionMovimientoInventario(Long refundLine,Long source,Long replenishment,BigDecimal quantity){
        idDevolucionLinea=refundLine;idMovimientoOrigen=source;idMovimientoReposicion=replenishment;cantidad=quantity;
    }
}
