package res.restaurante.restaurante.ventas.repositorio;

import java.math.BigDecimal;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import res.restaurante.restaurante.ventas.entidad.DevolucionMovimientoInventario;

public interface DevolucionMovimientoInventarioRepository extends JpaRepository<DevolucionMovimientoInventario,Long> {
    @Query(value = """
            SELECT coalesce(sum(d.cantidad),0)
            FROM devolucion_movimientos_inventario d
            WHERE d.id_movimiento_origen = :source
            """, nativeQuery = true)
    BigDecimal cantidadDevueltaDesde(@Param("source") Long source);
}
