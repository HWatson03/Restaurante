package res.restaurante.restaurante.inventario.entidad;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import res.restaurante.restaurante.config.audit.AuditableEntity;

@Entity @Table(name="lotes_inventario") @Getter @NoArgsConstructor(access=AccessLevel.PROTECTED)
public class LoteInventario extends AuditableEntity {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) @Column(name="id_lote_inventario") private Long idLoteInventario;
    @Column(name="id_sucursal", nullable=false) private Long idSucursal;
    @Column(name="id_producto", nullable=false) private Long idProducto;
    @Column(name="cantidad_inicial", nullable=false, precision=18, scale=6) private BigDecimal cantidadInicial;
    @Column(name="cantidad_restante", nullable=false, precision=18, scale=6) private BigDecimal cantidadRestante;
    @Column(name="fecha_vencimiento") private LocalDate fechaVencimiento;
    @Column(name="codigo_lote_externo", length=120) private String codigoLoteExterno;
    @Column(length=160) private String referencia;
    @Column(name="tipo_origen", nullable=false, length=20) private String tipoOrigen;
    @Column(name="fecha_recepcion", nullable=false) private Instant fechaRecepcion=Instant.now();

    public LoteInventario(Long sucursal, Long producto, BigDecimal cantidad, LocalDate vencimiento,
            String codigoLote, String referencia, String origen) {
        idSucursal=sucursal; idProducto=producto; cantidadInicial=cantidad; cantidadRestante=cantidad;
        fechaVencimiento=vencimiento; codigoLoteExterno=codigoLote; this.referencia=referencia;
        tipoOrigen=origen;
    }
    public void consumir(BigDecimal cantidad) { cantidadRestante=cantidadRestante.subtract(cantidad); }
    public void reponer(BigDecimal cantidad) { cantidadRestante=cantidadRestante.add(cantidad); }
}
