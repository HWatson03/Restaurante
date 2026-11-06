package res.restaurante.restaurante.inventario.entidad;

import java.math.BigDecimal;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import res.restaurante.restaurante.config.audit.AuditableEntity;

@Entity @Table(name="movimientos_inventario") @Getter @NoArgsConstructor(access=AccessLevel.PROTECTED)
public class MovimientoInventario extends AuditableEntity {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) @Column(name="id_movimiento_inventario") private Long idMovimientoInventario;
    @Column(name="id_sucursal",nullable=false) private Long idSucursal;
    @Column(name="id_producto",nullable=false) private Long idProducto;
    @Column(name="id_lote_inventario") private Long idLoteInventario;
    @Column(nullable=false,length=24) private String tipo;
    @Column(nullable=false,precision=18,scale=6) private BigDecimal cantidad;
    @Column(length=160) private String referencia;
    @Column(length=240) private String motivo;
    @Column(name="clave_idempotencia",length=100) private String claveIdempotencia;
    @Column(name="id_movimiento_revertido") private Long idMovimientoRevertido;
    @Column(name="id_consumo_interno") private Long idConsumoInterno;
    @Column(name="id_venta") private Long idVenta;
    @Column(name="id_devolucion") private Long idDevolucion;
    @Column(nullable=false) private boolean archivado=false;
    public void archivar(){archivado=true;}
    public MovimientoInventario(Long sucursal, Long producto, Long lote, String tipo, BigDecimal cantidad,
            String referencia, String motivo, String idempotencia, Long revertido) {
        idSucursal=sucursal; idProducto=producto; idLoteInventario=lote; this.tipo=tipo; this.cantidad=cantidad;
        this.referencia=referencia; this.motivo=motivo; claveIdempotencia=idempotencia;
        idMovimientoRevertido=revertido;
    }
    public void marcarRevertido(Long compensacion) { idMovimientoRevertido=compensacion; }
    public void asociarConsumoInterno(Long consumo) { idConsumoInterno=consumo; }
    public void asociarVenta(Long sale) { idVenta=sale; }
    public void asociarDevolucion(Long refund) { idDevolucion=refund; }
}
