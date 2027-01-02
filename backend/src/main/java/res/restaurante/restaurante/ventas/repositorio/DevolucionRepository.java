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

    @Query(value = "SELECT * FROM devoluciones WHERE id_sucursal = :branch AND clave_idempotencia = :key", nativeQuery = true)
    Optional<Devolucion> findByIdSucursalAndClaveIdempotencia(
            @Param("branch") Long branch,
            @Param("key") String key);

    @Query(value = "SELECT * FROM devoluciones WHERE id_venta = :sale ORDER BY fecha_devolucion ASC", nativeQuery = true)
    List<Devolucion> findAllByIdVentaOrderByFechaDevolucionAsc(@Param("sale") Long sale);
    @Query(value = """
            SELECT coalesce(sum(l.cantidad),0)
            FROM devolucion_lineas l
            WHERE l.id_pedido_linea = :line
              AND l.id_devolucion IN (
                SELECT d.id_devolucion
                FROM devoluciones d
                WHERE d.id_venta = :sale
              )
            """, nativeQuery = true)
    BigDecimal cantidadDevuelta(@Param("sale") Long sale,@Param("line") Long line);
    @Query(value = """
            SELECT coalesce(sum(l.importe),0)
            FROM devolucion_lineas l
            WHERE l.id_pedido_linea = :line
              AND l.id_devolucion IN (
                SELECT d.id_devolucion
                FROM devoluciones d
                WHERE d.id_venta = :sale
              )
            """, nativeQuery = true)
    BigDecimal importeDevueltoPorLinea(@Param("sale") Long sale,@Param("line") Long line);
    @Query(value = """
            SELECT coalesce(sum(d.importe_total),0)
            FROM devoluciones d
            WHERE d.id_venta = :sale
            """, nativeQuery = true)
    BigDecimal importeDevuelto(@Param("sale") Long sale);
}
