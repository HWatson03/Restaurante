package res.restaurante.restaurante.ventas.repositorio;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import res.restaurante.restaurante.ventas.entidad.Devolucion;

public interface DevolucionRepository extends JpaRepository<Devolucion,Long> {
    @Query(value="SELECT 1 FROM pg_advisory_xact_lock(hashtextextended(concat('devolucion-idem:',:branch,':',:key),471150))",nativeQuery=true)
    Integer bloquearIdempotencia(@Param("branch") Long branch,@Param("key") String key);
    Optional<Devolucion> findByIdSucursalAndClaveIdempotencia(Long branch,String key);
    List<Devolucion> findAllByIdVentaOrderByFechaDevolucionAsc(Long sale);
    @Query("select coalesce(sum(l.cantidad),0) from DevolucionLinea l where l.idPedidoLinea=:line and l.idDevolucion in (select d.idDevolucion from Devolucion d where d.idVenta=:sale)")
    BigDecimal cantidadDevuelta(@Param("sale") Long sale,@Param("line") Long line);
    @Query("select coalesce(sum(l.importe),0) from DevolucionLinea l where l.idPedidoLinea=:line and l.idDevolucion in (select d.idDevolucion from Devolucion d where d.idVenta=:sale)")
    BigDecimal importeDevueltoPorLinea(@Param("sale") Long sale,@Param("line") Long line);
    @Query("select coalesce(sum(d.importeTotal),0) from Devolucion d where d.idVenta=:sale")
    BigDecimal importeDevuelto(@Param("sale") Long sale);
}
