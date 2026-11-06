package res.restaurante.restaurante.ventas.repositorio;

import java.math.BigDecimal;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import res.restaurante.restaurante.ventas.entidad.DevolucionMovimientoInventario;

public interface DevolucionMovimientoInventarioRepository extends JpaRepository<DevolucionMovimientoInventario,Long> {
    @Query("select coalesce(sum(d.cantidad),0) from DevolucionMovimientoInventario d where d.idMovimientoOrigen=:source")
    BigDecimal cantidadDevueltaDesde(@Param("source") Long source);
}
