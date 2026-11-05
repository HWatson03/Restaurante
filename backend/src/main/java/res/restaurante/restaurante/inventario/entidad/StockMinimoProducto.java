package res.restaurante.restaurante.inventario.entidad;

import java.math.BigDecimal;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import res.restaurante.restaurante.config.audit.AuditableEntity;

@Entity @Table(name="stock_minimo_producto") @Getter @NoArgsConstructor(access=AccessLevel.PROTECTED)
public class StockMinimoProducto extends AuditableEntity {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) @Column(name="id_stock_minimo_producto") private Long idStockMinimoProducto;
    @Column(name="id_sucursal",nullable=false) private Long idSucursal;
    @Column(name="id_producto",nullable=false) private Long idProducto;
    @Column(name="cantidad_minima",nullable=false,precision=18,scale=6) private BigDecimal cantidadMinima;
    public StockMinimoProducto(Long branch,Long product,BigDecimal minimum){idSucursal=branch;idProducto=product;cantidadMinima=minimum;}
    public void actualizar(BigDecimal minimum){cantidadMinima=minimum;}
}
